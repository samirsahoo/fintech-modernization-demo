package com.samirsahoo.fintech.payment.saga;

public class IdempotencyKeyReusedException extends RuntimeException {

    public IdempotencyKeyReusedException(String idempotencyKey) {
        super("Idempotency key " + idempotencyKey + " was already used for a different payment");
    }
}
