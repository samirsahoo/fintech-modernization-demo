package com.samirsahoo.fintech.payment.saga;

import com.samirsahoo.fintech.payment.domain.Reservation;
import com.samirsahoo.fintech.payment.domain.ReservationRepository;
import com.samirsahoo.fintech.payment.legacy.AccountSnapshot;
import com.samirsahoo.fintech.payment.legacy.LegacyAccountClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Coordinates the payment saga: reserve funds against the (legacy) account,
 * then settle. Each step is its own local transaction in {@link PaymentSagaSteps};
 * this class holds no transaction of its own - it holds the sequencing and
 * the compensation decision, which is exactly what an orchestrated saga is.
 */
@Service
public class PaymentSagaOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(PaymentSagaOrchestrator.class);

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
            Reservation reservation = existing.get();
            log.info("Idempotency key {} already processed as reservation {} ({})",
                    idempotencyKey, reservation.getId(), reservation.getStatus());
            return new PaymentResult(PaymentStatus.DUPLICATE, reservation.getId(), reservation.getAccountId(),
                    reservation.getAmountCents(), reservation.getCurrency(),
                    "Request already processed - returning the original result");
        }

        // Step 1: validate against the legacy account (through the anti-corruption layer,
        // behind a circuit breaker) before committing to a reservation at all.
        AccountSnapshot account = legacyAccountClient.fetchAccount(accountId);
        if (!account.active() || account.balanceCents() < amountCents) {
            throw new InsufficientFundsException(accountId);
        }

        Reservation reservation = sagaSteps.reserve(idempotencyKey, accountId, amountCents, currency);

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
}
