package com.samirsahoo.fintech.payment.api;

import com.samirsahoo.fintech.payment.saga.PaymentResult;
import com.samirsahoo.fintech.payment.saga.PaymentSagaOrchestrator;
import com.samirsahoo.fintech.payment.saga.PaymentStatus;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * The "migrated" capability the strangler gateway routes /payments/** to.
 * Every request must carry an Idempotency-Key - payment endpoints are the
 * one place in this system where a retried request must never double-charge.
 */
@RestController
public class PaymentController {

    private final PaymentSagaOrchestrator paymentSagaOrchestrator;

    public PaymentController(PaymentSagaOrchestrator paymentSagaOrchestrator) {
        this.paymentSagaOrchestrator = paymentSagaOrchestrator;
    }

    @PostMapping("/payments")
    public ResponseEntity<PaymentResult> initiatePayment(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody PaymentRequest request) {

        PaymentResult result = paymentSagaOrchestrator.initiate(
                idempotencyKey, request.accountId(), request.amountCents(), request.currency());

        HttpStatus status = result.status() == PaymentStatus.SETTLED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result);
    }
}
