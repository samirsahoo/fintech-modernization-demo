package com.samirsahoo.fintech.payment.saga;

public enum PaymentStatus {
    SETTLED,
    FAILED,
    /** Same idempotency key seen before; the original result is returned unchanged. */
    DUPLICATE
}
