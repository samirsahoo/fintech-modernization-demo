package com.samirsahoo.fintech.legacy.account;

/** The wire shape a client actually receives - abbreviated field names and all. */
public record LegacyAccountRecord(String acctId, String acctHolder, long bal, String acctStatus) {

    public static LegacyAccountRecord from(Account account) {
        return new LegacyAccountRecord(account.getAcctId(), account.getAcctHolder(),
                account.getBal(), account.getAcctStatus());
    }
}
