package com.paylink.payment.port;

import com.paylink.payment.domain.PaymentStatus;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Appends state changes for FR-20 criterion 2. Read side is in the Support module. */
@FunctionalInterface
public interface PaymentTransitionRecorder {

    void record(
            UUID paymentId,
            PaymentStatus from,
            PaymentStatus to,
            String reason,
            OffsetDateTime occurredAt);
}
