package com.samirsahoo.fintech.payment.ledger;

import org.springframework.stereotype.Service;

import java.util.List;

/**
 * The CQRS read side: no balance column is ever stored or updated directly.
 * Instead this replays every POSTING_CREATED event for the account and sums
 * it on demand. Trivial at this data volume; the same replay is what a real
 * system would run (from a snapshot plus subsequent events) to answer an
 * auditor's "reconstruct the balance as of event N" question.
 */
@Service
public class LedgerProjectionService {

    private final LedgerEventRepository ledgerEventRepository;

    public LedgerProjectionService(LedgerEventRepository ledgerEventRepository) {
        this.ledgerEventRepository = ledgerEventRepository;
    }

    public long replayBalance(String accountId) {
        return events(accountId).stream()
                .filter(e -> e.getEventType() == LedgerEventType.POSTING_CREATED)
                .mapToLong(LedgerEvent::getAmountCents)
                .sum();
    }

    public List<LedgerEvent> events(String accountId) {
        return ledgerEventRepository.findByAccountIdOrderByOccurredAtAsc(accountId);
    }
}
