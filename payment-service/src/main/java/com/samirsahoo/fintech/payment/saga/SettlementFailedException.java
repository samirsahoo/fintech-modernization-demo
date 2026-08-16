package com.samirsahoo.fintech.payment.saga;

/**
 * Represents a failure in the settle step after funds were already reserved -
 * the case the compensating action exists for. In this demo it's triggered
 * deliberately by a sentinel amount (see PaymentSagaOrchestrator) so the
 * compensation path is easy to exercise without wiring up real chaos testing.
 */
public class SettlementFailedException extends RuntimeException {

    public SettlementFailedException(String reservationId) {
        super("Settlement failed for reservation " + reservationId);
    }
}
