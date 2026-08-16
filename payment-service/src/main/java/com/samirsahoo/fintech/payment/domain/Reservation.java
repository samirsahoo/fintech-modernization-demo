package com.samirsahoo.fintech.payment.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * The saga's local state for a single payment attempt. Payment-service owns
 * this table exclusively - no other service ever queries it directly
 * (database-per-service), and the idempotency key is what makes a retried
 * request safe rather than a duplicate charge.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class Reservation {

    @Id
    private String id = UUID.randomUUID().toString();

    @Column(unique = true, nullable = false)
    private String idempotencyKey;

    private String accountId;
    private long amountCents;
    private String currency;

    @Enumerated(EnumType.STRING)
    private ReservationStatus status;

    private Instant createdAt = Instant.now();

    public Reservation(String idempotencyKey, String accountId, long amountCents, String currency) {
        this.idempotencyKey = idempotencyKey;
        this.accountId = accountId;
        this.amountCents = amountCents;
        this.currency = currency;
        this.status = ReservationStatus.RESERVED;
    }
}
