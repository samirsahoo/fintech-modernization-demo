package com.samirsahoo.fintech.legacy.settlement;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Old-style settlement record: processed synchronously, no compensation model. */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class Settlement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    private String acctId;
    private long amt;
    private String status;
    private Instant processedAt;

    public Settlement(String acctId, long amt, String status) {
        this.acctId = acctId;
        this.amt = amt;
        this.status = status;
        this.processedAt = Instant.now();
    }
}
