package com.samirsahoo.fintech.payment.ledger;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Append-only. Rows here are never updated or deleted - the current balance
 * is a projection computed by replaying them (see {@link LedgerProjectionService}),
 * not a column that gets mutated in place. That's what makes "what was the
 * balance as of last Tuesday, and why" an answerable question during an audit.
 */
@Entity
@Getter
@NoArgsConstructor
public class LedgerEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    private String accountId;
    private String reservationId;

    @Enumerated(EnumType.STRING)
    private LedgerEventType eventType;

    /** Positive for money in, negative for money out/released. */
    private long amountCents;

    private Instant occurredAt;

    public LedgerEvent(String accountId, String reservationId, LedgerEventType eventType, long amountCents) {
        this.accountId = accountId;
        this.reservationId = reservationId;
        this.eventType = eventType;
        this.amountCents = amountCents;
        this.occurredAt = Instant.now();
    }
}
