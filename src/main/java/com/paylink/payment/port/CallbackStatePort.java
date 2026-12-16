package com.paylink.payment.port;

import java.util.UUID;

/**
 * Port for Joy's idempotent payment-state update on verified TopUpNet callbacks (J-CB-01, FR-14).
 * Replaced when J-CB-01 is implemented on {@code PaymentService}.
 */
public interface CallbackStatePort {

    CallbackApplyResult applyVerifiedCallback(CallbackCommand command);

    enum CallbackOutcome {
        COMPLETED,
        FAILED
    }

    enum ApplyStatus {
        APPLIED,
        ALREADY_FINAL,
        PLACEHOLDER_RECORDED
    }

    record CallbackCommand(
            String callbackEventId,
            String paymentReference,
            CallbackOutcome outcome,
            String billerExternalRef,
            String failureCode,
            String failureReason) {}

    record CallbackApplyResult(
            ApplyStatus status,
            UUID paymentId,
            UUID customerId,
            UUID walletId,
            UUID agentId,
            UUID billerId,
            UUID serviceId,
            String billAmount,
            String feeAmount,
            String totalAmount) {}
}
