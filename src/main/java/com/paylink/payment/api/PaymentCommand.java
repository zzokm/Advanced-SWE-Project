package com.paylink.payment.api;

import java.math.BigDecimal;
import java.util.UUID;

/** Input for initiating a payment (FR-9). */
public record PaymentCommand(
        UUID customerId,
        UUID walletId,
        UUID billerId,
        UUID serviceId,
        BigDecimal billAmount,
        String idempotencyKey,
        UUID agentId) {

    public PaymentCommand {
        if (agentId == null) {
            // optional
        }
    }
}
