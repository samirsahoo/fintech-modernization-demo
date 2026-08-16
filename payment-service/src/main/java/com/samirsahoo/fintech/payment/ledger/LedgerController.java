package com.samirsahoo.fintech.payment.ledger;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class LedgerController {

    private final LedgerProjectionService ledgerProjectionService;

    public LedgerController(LedgerProjectionService ledgerProjectionService) {
        this.ledgerProjectionService = ledgerProjectionService;
    }

    /** Balance computed live, by replaying events - not read from a stored column. */
    @GetMapping("/ledger/{accountId}/balance")
    public BalanceView balance(@PathVariable String accountId) {
        return new BalanceView(accountId, ledgerProjectionService.replayBalance(accountId));
    }

    @GetMapping("/ledger/{accountId}/events")
    public List<LedgerEvent> events(@PathVariable String accountId) {
        return ledgerProjectionService.events(accountId);
    }

    public record BalanceView(String accountId, long settledBalanceCents) {
    }
}
