package com.samirsahoo.fintech.payment.outbox;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Written in the same local transaction as the ledger posting it describes -
 * that's the whole trick. If the transaction commits, both rows exist; if it
 * rolls back, neither does. There's no window where the ledger says one thing
 * and downstream consumers were told another. {@link OutboxRelay} is a
 * separate process that reads this table asynchronously and does not
 * participate in that transaction at all.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    private String aggregateId;
    private String eventType;

    @Lob
    private String payload;

    private Instant createdAt = Instant.now();
    private Instant publishedAt;

    public OutboxEvent(String aggregateId, String eventType, String payload) {
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.payload = payload;
    }
}
