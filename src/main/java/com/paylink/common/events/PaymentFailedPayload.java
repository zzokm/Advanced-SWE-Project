package com.paylink.common.events;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Payload of {@code payment.failed}. Money fields are decimal strings with 2 places. {@code
 * agentId} and {@code failureCode} may be null until the failure code list exists.
 */
public record PaymentFailedPayload(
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
        String failureCode,
        String failureReason,
        String resolvedBy,
        OffsetDateTime failedAt) {}
