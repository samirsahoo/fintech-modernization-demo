package com.samirsahoo.fintech.payment.legacy;

/** Thrown by the circuit breaker's fallback when the legacy account API can't be reached. */
public class AccountUnavailableException extends RuntimeException {

    public AccountUnavailableException(String accountId, Throwable cause) {
        super("Account " + accountId + " is temporarily unavailable (legacy account service unreachable)", cause);
    }
}
