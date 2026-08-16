package com.samirsahoo.fintech.legacy.account;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Deliberately old-shaped: balance kept in cents on a plain long, status kept
 * as a single legacy code ("A" / "F") rather than an enum. New services never
 * see this entity directly - {@link com.samirsahoo.fintech.legacy.account.LegacyAccountRecord}
 * is what actually crosses the wire, and it's payment-service's job to translate it.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Account {

    @Id
    private String acctId;

    private String acctHolder;

    private long bal;

    /** "A" = active, "F" = frozen - a real legacy system would have a dozen of these. */
    private String acctStatus;
}
