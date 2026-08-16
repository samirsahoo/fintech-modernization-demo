package com.samirsahoo.fintech.payment.legacy;

/**
 * Mirrors the wire shape legacy-settlement-service actually returns. Kept
 * private to this package on purpose - nothing outside {@code legacy} should
 * ever see abbreviated field names or legacy status codes; that's the whole
 * point of the anti-corruption layer.
 */
record LegacyAccountRecord(String acctId, String acctHolder, long bal, String acctStatus) {
}
