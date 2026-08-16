package com.samirsahoo.fintech.legacy.settlement;

import com.samirsahoo.fintech.legacy.common.LegacyEnvelope;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Represents settlement capability that has <em>not</em> been migrated yet.
 * The strangler facade routes straight here for anything under /settlements,
 * unchanged, while /payments goes to the new payment-service instead.
 */
@RestController
public class SettlementController {

    private final SettlementRepository settlementRepository;

    public SettlementController(SettlementRepository settlementRepository) {
        this.settlementRepository = settlementRepository;
    }

    @PostMapping("/settlements")
    public LegacyEnvelope<Settlement> processSettlement(@RequestBody SettlementRequest request) {
        Settlement settlement = new Settlement(request.acctId(), request.amt(), "PROCESSED");
        return LegacyEnvelope.ok(settlementRepository.save(settlement));
    }
}
