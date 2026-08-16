package com.samirsahoo.fintech.payment.saga;

import java.time.Instant;

/** The shape published through the outbox to notification-service. */
public record PaymentSettledEvent(String reservationId, String accountId, long amountCents,
                                   String currency, Instant settledAt) {
}
