package com.samirsahoo.fintech.notification;

import java.time.Instant;

/**
 * A local copy of the event shape payment-service publishes, not a shared
 * class. In a real system this contract would be governed by a schema
 * registry or a versioned event catalog - each service still owns its own
 * copy of "what I expect to receive."
 */
public record PaymentSettledEventDto(String reservationId, String accountId, long amountCents,
                                      String currency, Instant settledAt) {
}
