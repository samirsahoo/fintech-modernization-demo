package com.samirsahoo.fintech.payment.saga;

public record PaymentResult(PaymentStatus status, String reservationId, String accountId,
                             long amountCents, String currency, String message) {
}
