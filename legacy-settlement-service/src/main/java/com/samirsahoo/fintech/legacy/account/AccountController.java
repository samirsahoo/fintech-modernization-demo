package com.samirsahoo.fintech.legacy.account;

import com.samirsahoo.fintech.legacy.common.LegacyEnvelope;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountController {

    private final AccountRepository accountRepository;

    public AccountController(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    /**
     * The one endpoint payment-service's anti-corruption layer calls. Real legacy
     * estates are rarely this forgiving - this at least returns JSON instead of
     * a fixed-width flat file.
     */
    @GetMapping("/accounts/{acctId}")
    public ResponseEntity<LegacyEnvelope<LegacyAccountRecord>> getAccount(@PathVariable String acctId) {
        return accountRepository.findById(acctId)
                .map(account -> ResponseEntity.ok(LegacyEnvelope.ok(LegacyAccountRecord.from(account))))
                .orElseGet(() -> ResponseEntity.status(404).body(LegacyEnvelope.error("ACCT_NOT_FOUND")));
    }
}
