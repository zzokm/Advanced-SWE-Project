package com.paylink.payment.web;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.Map;

/** Request body for POST /api/v1/payments (FR-9). The idempotency key travels in a header. */
public record InitiatePaymentRequest(
        @NotNull UUID customerId,
        @NotNull UUID walletId,
        @NotNull UUID billerId,
        @NotNull UUID serviceId,
        @NotNull @DecimalMin("0.01") @Digits(integer = 16, fraction = 2) BigDecimal billAmount,
        UUID agentId,
        Map<String, String> customerInput) {
    public InitiatePaymentRequest {
        customerInput = customerInput == null ? Map.of() : Map.copyOf(customerInput);
    }
}
