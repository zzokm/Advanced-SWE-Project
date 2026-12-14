package com.paylink.common.events;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Payload of {@code payment.completed}. Money fields are decimal strings with 2 places, such as
 * "352.50". {@code agentId} and {@code billerReference} may be null.
 */
public record PaymentCompletedPayload(
        UUID paymentId,
        String paymentReference,
        UUID customerId,
        UUID walletId,
        UUID agentId,
        UUID billerId,
        UUID serviceId,
        String billAmount,
        String feeAmount,
        String totalAmount,
        String billerReference,
        String resolvedBy,
        OffsetDateTime completedAt) {}
