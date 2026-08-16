package com.samirsahoo.fintech.payment.saga;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.samirsahoo.fintech.payment.domain.Reservation;
import com.samirsahoo.fintech.payment.domain.ReservationRepository;
import com.samirsahoo.fintech.payment.domain.ReservationStatus;
import com.samirsahoo.fintech.payment.ledger.LedgerEvent;
import com.samirsahoo.fintech.payment.ledger.LedgerEventRepository;
import com.samirsahoo.fintech.payment.ledger.LedgerEventType;
import com.samirsahoo.fintech.payment.outbox.OutboxEvent;
import com.samirsahoo.fintech.payment.outbox.OutboxEventRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Each method here is its own local ACID transaction - that's what makes this
 * a saga rather than a single distributed transaction spanning both steps.
 * A crash between {@link #reserve} and {@link #settle} leaves a RESERVED row
 * behind rather than a half-written mess; {@link #compensateRelease} is the
 * explicit undo for that case, not a database rollback.
 */
@Component
public class PaymentSagaSteps {

    /** Sentinel used purely to demo the compensation path - see the README. */
    public static final long POISON_PILL_AMOUNT_CENTS = 99_999L;

    private final ReservationRepository reservationRepository;
    private final LedgerEventRepository ledgerEventRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public PaymentSagaSteps(ReservationRepository reservationRepository,
                             LedgerEventRepository ledgerEventRepository,
                             OutboxEventRepository outboxEventRepository,
                             ObjectMapper objectMapper) {
        this.reservationRepository = reservationRepository;
        this.ledgerEventRepository = ledgerEventRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Reservation reserve(String idempotencyKey, String accountId, long amountCents, String currency) {
        Reservation reservation = new Reservation(idempotencyKey, accountId, amountCents, currency);
        reservationRepository.save(reservation);
        ledgerEventRepository.save(new LedgerEvent(accountId, reservation.getId(),
                LedgerEventType.RESERVATION_CREATED, 0L));
        return reservation;
    }

    /**
     * The settle step: writes the ledger posting and the outbox event in the
     * same transaction (the outbox pattern). If this throws, the reservation
     * stays RESERVED and the caller is responsible for compensating.
     */
    @Transactional
    public void settle(Reservation reservation) {
        if (reservation.getAmountCents() == POISON_PILL_AMOUNT_CENTS) {
            throw new SettlementFailedException(reservation.getId());
        }

        ledgerEventRepository.save(new LedgerEvent(reservation.getAccountId(), reservation.getId(),
                LedgerEventType.POSTING_CREATED, reservation.getAmountCents()));

        PaymentSettledEvent event = new PaymentSettledEvent(reservation.getId(), reservation.getAccountId(),
                reservation.getAmountCents(), reservation.getCurrency(), Instant.now());
        outboxEventRepository.save(new OutboxEvent(reservation.getAccountId(), "PaymentSettled", toJson(event)));

        reservation.setStatus(ReservationStatus.SETTLED);
        reservationRepository.save(reservation);
    }

    /** The compensating action: undoes the reservation without ever having touched the settled balance. */
    @Transactional
    public void compensateRelease(Reservation reservation) {
        ledgerEventRepository.save(new LedgerEvent(reservation.getAccountId(), reservation.getId(),
                LedgerEventType.RESERVATION_RELEASED, 0L));
        reservation.setStatus(ReservationStatus.RELEASED);
        reservationRepository.save(reservation);
    }

    private String toJson(PaymentSettledEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize outbox payload", e);
        }
    }
}
