package com.paylink.support.port;

import java.time.OffsetDateTime;
import java.util.UUID;

/** A payment as support sees it. Amounts are decimal strings. */
public record PaymentDetail(
        UUID paymentId,
        String reference,
        UUID customerId,
        UUID billerId,
        UUID serviceId,
        String billAmount,
        String feeAmount,
        String totalAmount,
        String state,
        String failureCode,
        String failureReason,
        int retryCount,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {}
