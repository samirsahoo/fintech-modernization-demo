package com.samirsahoo.fintech.payment.legacy;

/** The anti-corruption layer itself: legacy wire shape in, clean domain model out. */
final class LegacyAccountAdapter {

    private LegacyAccountAdapter() {
    }

    static AccountSnapshot toSnapshot(LegacyAccountRecord record) {
        return new AccountSnapshot(
                record.acctId(),
                record.acctHolder(),
                record.bal(),
                "A".equals(record.acctStatus())
        );
    }
}
