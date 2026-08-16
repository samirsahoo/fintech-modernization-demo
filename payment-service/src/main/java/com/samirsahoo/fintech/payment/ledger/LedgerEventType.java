package com.samirsahoo.fintech.payment.ledger;

public enum LedgerEventType {
    /** Funds set aside; does not move the settled balance yet. */
    RESERVATION_CREATED,
    /** The saga's settle step - this is the event the balance replay counts. */
    POSTING_CREATED,
    /** Compensating action: a reservation was released without settling. */
    RESERVATION_RELEASED
}
