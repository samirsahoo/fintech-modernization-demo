package com.samirsahoo.fintech.payment.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record PaymentRequest(
        @NotBlank String accountId,
        @Positive long amountCents,
        @NotBlank String currency
) {
}
