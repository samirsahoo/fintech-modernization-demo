package com.samirsahoo.fintech.payment.legacy;

/**
 * The clean model everything outside this package works with. No abbreviated
 * field names, no single-letter status codes - those legacy details never
 * leak past {@link LegacyAccountAdapter}.
 */
public record AccountSnapshot(String accountId, String holderName, long balanceCents, boolean active) {
}
