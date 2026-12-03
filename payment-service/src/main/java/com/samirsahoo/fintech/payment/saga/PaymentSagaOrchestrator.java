package com.samirsahoo.fintech.payment.saga;

import com.samirsahoo.fintech.payment.domain.Reservation;
import com.samirsahoo.fintech.payment.domain.ReservationRepository;
import com.samirsahoo.fintech.payment.legacy.AccountSnapshot;
import com.samirsahoo.fintech.payment.legacy.LegacyAccountClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Stream;

/**
 * Coordinates the payment saga: reserve funds against the (legacy) account,
 * then settle. Each step is its own local transaction in {@link PaymentSagaSteps};
 * this class holds no transaction of its own - it holds the sequencing and
 * the compensation decision, which is exactly what an orchestrated saga is.
 */
@Service
public class PaymentSagaOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(PaymentSagaOrchestrator.class);

    private final Lock[] accountLocks = Stream.generate(ReentrantLock::new).limit(64).toArray(Lock[]::new);

    private final ReservationRepository reservationRepository;
    private final PaymentSagaSteps sagaSteps;
    private final LegacyAccountClient legacyAccountClient;

    public PaymentSagaOrchestrator(ReservationRepository reservationRepository,
                                    PaymentSagaSteps sagaSteps,
                                    LegacyAccountClient legacyAccountClient) {
        this.reservationRepository = reservationRepository;
        this.sagaSteps = sagaSteps;
        this.legacyAccountClient = legacyAccountClient;
    }

    public PaymentResult initiate(String idempotencyKey, String accountId, long amountCents, String currency) {
        Optional<Reservation> existing = reservationRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return duplicateOf(existing.get(), accountId, amountCents, currency);
        }

        // Step 1: validate against the legacy account (through the anti-corruption layer,
        // behind a circuit breaker) before committing to a reservation at all.
        AccountSnapshot account = legacyAccountClient.fetchAccount(accountId);
        if (!account.active()) {
            throw new InsufficientFundsException(accountId);
        }

        // Checking available funds and reserving them must not interleave with another
        // payment on the same account. reserve() commits before the lock is released.
        // The lock is in-memory, so it only protects a single instance; multiple
        // instances would need a database lock or a versioned account row.
        Reservation reservation;
        Lock lock = accountLocks[Math.floorMod(accountId.hashCode(), accountLocks.length)];
        lock.lock();
        try {
            // A concurrent retry may have reserved under this key since the first lookup.
            existing = reservationRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return duplicateOf(existing.get(), accountId, amountCents, currency);
            }
            // Legacy never learns about payments made here, so subtract what we hold.
            long available = account.balanceCents() - reservationRepository.sumHeldAmountCents(accountId);
            if (available < amountCents) {
                throw new InsufficientFundsException(accountId);
            }
            reservation = sagaSteps.reserve(idempotencyKey, accountId, amountCents, currency);
        } finally {
            lock.unlock();
        }

        try {
            sagaSteps.settle(reservation);
            log.info("Reservation {} settled for account {}", reservation.getId(), accountId);
            return new PaymentResult(PaymentStatus.SETTLED, reservation.getId(), accountId,
                    amountCents, currency, "Payment settled");
        } catch (SettlementFailedException ex) {
            log.warn("Settlement failed for reservation {} - compensating", reservation.getId());
            sagaSteps.compensateRelease(reservation);
            return new PaymentResult(PaymentStatus.FAILED, reservation.getId(), accountId,
                    amountCents, currency, "Settlement failed; reservation released");
        }
    }

    /** A retry must describe the same payment; anything else is a client bug, not a duplicate. */
    private PaymentResult duplicateOf(Reservation original, String accountId, long amountCents, String currency) {
        if (!original.getAccountId().equals(accountId)
                || original.getAmountCents() != amountCents
                || !original.getCurrency().equals(currency)) {
            throw new IdempotencyKeyReusedException(original.getIdempotencyKey());
        }
        log.info("Idempotency key {} already processed as reservation {} ({})",
                original.getIdempotencyKey(), original.getId(), original.getStatus());
        return new PaymentResult(PaymentStatus.DUPLICATE, original.getId(), original.getAccountId(),
                original.getAmountCents(), original.getCurrency(),
                "Request already processed - returning the original result");
    }
}
