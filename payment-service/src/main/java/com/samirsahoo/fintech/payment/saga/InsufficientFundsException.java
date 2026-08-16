package com.samirsahoo.fintech.payment.saga;

public class InsufficientFundsException extends RuntimeException {

    public InsufficientFundsException(String accountId) {
        super("Account " + accountId + " does not have sufficient available balance for this payment");
    }
}
