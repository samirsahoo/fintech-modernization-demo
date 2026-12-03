package com.samirsahoo.fintech.notification;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Getter
@NoArgsConstructor
public class NotificationRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(unique = true)
    private String reservationId;
    private String accountId;
    private long amountCents;
    private String currency;
    private Instant settledAt;
    private Instant receivedAt;

    public NotificationRecord(PaymentSettledEventDto event) {
        this.reservationId = event.reservationId();
        this.accountId = event.accountId();
        this.amountCents = event.amountCents();
        this.currency = event.currency();
        this.settledAt = event.settledAt();
        this.receivedAt = Instant.now();
    }
}
