package com.paylink.support.port;

import java.time.OffsetDateTime;

/** One stored biller submission with its safe outcome (FR-20 criterion 3). */
public record BillerCallLine(
        OffsetDateTime calledAt,
        String operation,
        String outcome,
        String failureCode,
        String externalReference,
        String amount,
        int durationMillis) {}
