package com.samirsahoo.fintech.payment.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, String> {

    Optional<Reservation> findByIdempotencyKey(String idempotencyKey);

    /** Funds already spoken for: in-flight and settled reservations. Released ones don't count. */
    @Query("""
            select coalesce(sum(r.amountCents), 0) from Reservation r
            where r.accountId = :accountId
              and r.status in (com.samirsahoo.fintech.payment.domain.ReservationStatus.RESERVED,
                               com.samirsahoo.fintech.payment.domain.ReservationStatus.SETTLED)""")
    long sumHeldAmountCents(@Param("accountId") String accountId);
}
