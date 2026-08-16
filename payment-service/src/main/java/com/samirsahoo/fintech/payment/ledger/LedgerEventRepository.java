package com.samirsahoo.fintech.payment.ledger;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LedgerEventRepository extends JpaRepository<LedgerEvent, String> {

    List<LedgerEvent> findByAccountIdOrderByOccurredAtAsc(String accountId);
}
