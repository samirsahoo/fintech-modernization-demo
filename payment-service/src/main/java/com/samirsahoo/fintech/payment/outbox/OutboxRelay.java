package com.samirsahoo.fintech.payment.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;

/**
 * The relay half of the outbox pattern. Runs out-of-band from the transaction
 * that wrote the events, polling for unpublished rows and pushing them to
 * notification-service. Delivery here is at-least-once: if the HTTP call
 * succeeds but this process dies before marking the row published, the event
 * is resent on the next poll. A production relay would use Kafka/CDC (e.g.
 * Debezium) instead of polling - this version keeps the demo dependency-free.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository outboxEventRepository;
    private final RestClient notificationServiceClient;

    public OutboxRelay(OutboxEventRepository outboxEventRepository,
                        @Qualifier("notificationServiceClient") RestClient notificationServiceClient) {
        this.outboxEventRepository = outboxEventRepository;
        this.notificationServiceClient = notificationServiceClient;
    }

    @Scheduled(fixedDelayString = "${outbox.relay.poll-interval-ms:2000}")
    public void relayPendingEvents() {
        List<OutboxEvent> pending = outboxEventRepository.findByPublishedAtIsNullOrderByCreatedAtAsc();
        for (OutboxEvent event : pending) {
            try {
                notificationServiceClient.post()
                        .uri("/events/ledger")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(event.getPayload())
                        .retrieve()
                        .toBodilessEntity();

                event.setPublishedAt(Instant.now());
                outboxEventRepository.save(event);
                log.info("Relayed outbox event {} ({}) for aggregate {}",
                        event.getId(), event.getEventType(), event.getAggregateId());
            } catch (Exception ex) {
                log.warn("Failed to relay outbox event {} - will retry on next poll: {}",
                        event.getId(), ex.getMessage());
            }
        }
    }
}
