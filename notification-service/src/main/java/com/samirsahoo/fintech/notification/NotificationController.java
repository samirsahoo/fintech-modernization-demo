package com.samirsahoo.fintech.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class NotificationController {

    private static final Logger log = LoggerFactory.getLogger(NotificationController.class);

    private final NotificationRepository notificationRepository;

    public NotificationController(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /** What the outbox relay calls. This service has no idea an outbox exists upstream. */
    @PostMapping("/events/ledger")
    public ResponseEntity<Void> receiveLedgerEvent(
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId,
            @RequestBody PaymentSettledEventDto event) {
        // The relay delivers at-least-once. A redelivery must still get a 2xx,
        // otherwise the relay never marks it published and retries forever.
        if (notificationRepository.existsByReservationId(event.reservationId())) {
            return ResponseEntity.accepted().build();
        }
        try {
            notificationRepository.save(new NotificationRecord(event));
        } catch (DataIntegrityViolationException ex) {
            // A concurrent delivery won the race; rethrow if the row is not actually there.
            if (!notificationRepository.existsByReservationId(event.reservationId())) {
                throw ex;
            }
            return ResponseEntity.accepted().build();
        }
        log.info("[{}] Notification recorded for reservation {} (account {}, {} {})",
                correlationId, event.reservationId(), event.accountId(), event.amountCents(), event.currency());
        return ResponseEntity.accepted().build();
    }

    @GetMapping("/notifications")
    public List<NotificationRecord> listNotifications() {
        return notificationRepository.findAll();
    }
}
