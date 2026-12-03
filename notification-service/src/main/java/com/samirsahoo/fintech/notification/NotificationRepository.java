package com.samirsahoo.fintech.notification;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<NotificationRecord, String> {

    boolean existsByReservationId(String reservationId);
}
