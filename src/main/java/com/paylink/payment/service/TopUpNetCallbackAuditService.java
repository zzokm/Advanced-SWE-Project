package com.paylink.payment.service;

import com.paylink.audit.api.AuditEntry;
import com.paylink.audit.api.AuditPort;
import com.paylink.common.events.EventEnvelope;
import com.paylink.common.events.EventNames;
import com.paylink.common.events.EventPublisher;
import com.paylink.common.events.PaymentCompletedPayload;
import com.paylink.common.events.PaymentFailedPayload;
import com.paylink.payment.port.CallbackStatePort;
import com.paylink.payment.port.CallbackStatePort.ApplyStatus;
import com.paylink.payment.port.CallbackStatePort.CallbackApplyResult;
import com.paylink.payment.port.CallbackStatePort.CallbackCommand;
import com.paylink.payment.port.CallbackStatePort.CallbackOutcome;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Duplicate-safe callback audit and lifecycle event convention for TopUpNet callbacks (A-CB-01,
 * hard case #6). Records one audit entry and publishes at most one event per unique callbackEventId.
 */
@Service
public class TopUpNetCallbackAuditService {

    private final CallbackStatePort callbackState;
    private final AuditPort audit;
    private final EventPublisher events;
    private final Clock clock;
    private final Set<String> seenEventIds = ConcurrentHashMap.newKeySet();

    public TopUpNetCallbackAuditService(
            CallbackStatePort callbackState,
            AuditPort audit,
            EventPublisher events,
            Clock clock) {
        this.callbackState = Objects.requireNonNull(callbackState, "callbackState");
        this.audit = Objects.requireNonNull(audit, "audit");
        this.events = Objects.requireNonNull(events, "events");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public CallbackHandlingResult handleVerifiedCallback(CallbackCommand command) {
        Objects.requireNonNull(command, "command");
        if (command.callbackEventId() == null || command.callbackEventId().isBlank()) {
            throw new IllegalArgumentException("callbackEventId is required");
        }
        if (command.paymentReference() == null || command.paymentReference().isBlank()) {
            throw new IllegalArgumentException("paymentReference is required");
        }

        UUID referenceEntityId = UUID.nameUUIDFromBytes(command.paymentReference().getBytes());
        if (!seenEventIds.add(command.callbackEventId())) {
            audit.record(
                    AuditEntry.bySystem(
                            "CALLBACK_DUPLICATE_IGNORED",
                            "PAYMENT",
                            referenceEntityId,
                            "Duplicate TopUpNet callback ignored: " + command.callbackEventId()));
            return new CallbackHandlingResult(true, ApplyStatus.ALREADY_FINAL);
        }

        CallbackApplyResult applied = callbackState.applyVerifiedCallback(command);
        audit.record(
                AuditEntry.bySystem(
                        "CALLBACK_PROCESSED",
                        "PAYMENT",
                        applied.paymentId(),
                        "TopUpNet callback " + command.callbackEventId() + " -> " + command.outcome()));

        if (applied.status() != ApplyStatus.ALREADY_FINAL) {
            publishCallbackEvent(command, applied);
        }
        return new CallbackHandlingResult(false, applied.status());
    }

    private void publishCallbackEvent(CallbackCommand command, CallbackApplyResult applied) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (command.outcome() == CallbackOutcome.COMPLETED) {
            events.publish(
                    EventEnvelope.of(
                            EventNames.PAYMENT_COMPLETED,
                            new PaymentCompletedPayload(
                                    applied.paymentId(),
                                    command.paymentReference(),
                                    applied.customerId(),
                                    applied.walletId(),
                                    applied.agentId(),
                                    applied.billerId(),
                                    applied.serviceId(),
                                    applied.billAmount(),
                                    applied.feeAmount(),
                                    applied.totalAmount(),
                                    command.billerExternalRef(),
                                    "CALLBACK",
                                    now)));
        } else {
            events.publish(
                    EventEnvelope.of(
                            EventNames.PAYMENT_FAILED,
                            new PaymentFailedPayload(
                                    applied.paymentId(),
                                    command.paymentReference(),
                                    applied.customerId(),
                                    applied.walletId(),
                                    applied.agentId(),
                                    applied.billerId(),
                                    applied.serviceId(),
                                    applied.billAmount(),
                                    applied.feeAmount(),
                                    applied.totalAmount(),
                                    command.failureCode(),
                                    command.failureReason(),
                                    "CALLBACK",
                                    now)));
        }
    }

    public record CallbackHandlingResult(boolean duplicate, ApplyStatus applyStatus) {}
}
