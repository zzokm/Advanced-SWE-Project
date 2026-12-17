package com.paylink.payment.port;

import java.util.Optional;
import java.util.UUID;

/**
 * Port for Joy's idempotent payment-state update on verified TopUpNet callbacks (J-CB-01, FR-14).
 * Implementations must transition the payment at most once and must not change a final payment.
 */
public interface CallbackStatePort {

    CallbackApplyResult applyVerifiedCallback(CallbackCommand command);

    /** Resolves the stored payment id for duplicate audit records without changing state. */
    default Optional<UUID> findPaymentId(CallbackCommand command) {
        return Optional.empty();
    }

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
            String failureReason) {}
}
