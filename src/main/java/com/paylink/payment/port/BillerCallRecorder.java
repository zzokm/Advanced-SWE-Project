package com.paylink.payment.port;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Appends safe metadata about outbound biller submissions for FR-20 criterion 3. */
@FunctionalInterface
public interface BillerCallRecorder {

    void record(BillerCall call);

    /** No provider text is stored: only the safe code and the biller's own reference. */
    record BillerCall(
            UUID paymentId,
            String reference,
            String operation,
            String outcome,
            String failureCode,
            String externalReference,
            BigDecimal amount,
            int durationMillis,
            OffsetDateTime calledAt) {}
}
