package com.paylink.payment.api;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.Map;

/** Input for initiating a payment (FR-9). */
public record PaymentCommand(
        UUID customerId,
        UUID walletId,
        UUID billerId,
        UUID serviceId,
        BigDecimal billAmount,
        String idempotencyKey,
        UUID agentId,
        Map<String, String> customerInput) {

    public PaymentCommand(
            UUID customerId, UUID walletId, UUID billerId, UUID serviceId,
            BigDecimal billAmount, String idempotencyKey, UUID agentId) {
        this(customerId, walletId, billerId, serviceId, billAmount, idempotencyKey, agentId, Map.of());
    }

    public PaymentCommand {
        customerInput = customerInput == null ? Map.of() : Map.copyOf(customerInput);
    }
}
