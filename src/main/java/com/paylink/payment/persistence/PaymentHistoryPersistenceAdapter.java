package com.paylink.payment.persistence;

import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.BillerCallRecorder;
import com.paylink.payment.port.PaymentTransitionRecorder;
import com.paylink.support.port.BillerCallLine;
import com.paylink.support.port.BillerCallLookupPort;
import com.paylink.support.port.TransitionLine;
import com.paylink.support.port.PaymentTransitionLookupPort;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Stores and reads the state transitions and biller calls shown in FR-20. */
@Component
public class PaymentHistoryPersistenceAdapter
        implements PaymentTransitionRecorder,
                PaymentTransitionLookupPort,
                BillerCallRecorder,
                BillerCallLookupPort {

    private final PaymentTransitionRepository transitions;
    private final BillerCallRepository calls;
    private final PaymentJpaRepository payments;
    private final ApplicationEventPublisher events;

    public PaymentHistoryPersistenceAdapter(
            PaymentTransitionRepository transitions,
            BillerCallRepository calls,
            PaymentJpaRepository payments, ApplicationEventPublisher events) {
        this.transitions = transitions;
        this.calls = calls;
        this.payments = payments;
        this.events = events;
    }

    @Override
    @Transactional
    public void record(
            UUID paymentId,
            PaymentStatus from,
            PaymentStatus to,
            String reason,
            OffsetDateTime occurredAt) {
        transitions.save(new PaymentTransitionEntity(paymentId, from, to, reason, occurredAt));
        if (to == PaymentStatus.UNKNOWN || to == PaymentStatus.REJECTED) {
            payments.findById(paymentId).ifPresent(payment -> events.publishEvent(
                    new com.paylink.payment.api.PaymentAttentionRequired(
                            paymentId, payment.getCustomerId(), payment.getReference(), to == PaymentStatus.UNKNOWN)));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransitionLine> transitionsFor(UUID paymentId) {
        return transitions.findByPaymentIdOrderByOccurredAtAsc(paymentId).stream()
                .map(
                        entity ->
                                new TransitionLine(
                                        entity.getOccurredAt(),
                                        entity.getFromState() == null
                                                ? null
                                                : entity.getFromState().name(),
                                        entity.getToState().name(),
                                        entity.getReason()))
                .toList();
    }

    @Override
    @Transactional
    public void record(BillerCall call) {
        UUID paymentId =
                call.paymentId() != null
                        ? call.paymentId()
                        : payments.findByReference(call.reference())
                                .map(PaymentEntity::getId)
                                .orElse(null);
        if (paymentId == null) {
            return;
        }
        calls.save(
                new BillerCallEntity(
                        paymentId,
                        call.reference(),
                        call.operation(),
                        call.outcome(),
                        call.failureCode(),
                        call.externalReference(),
                        call.amount(),
                        call.durationMillis(),
                        call.calledAt()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillerCallLine> callsFor(UUID paymentId) {
        return calls.findByPaymentIdOrderByCalledAtAsc(paymentId).stream()
                .map(
                        entity ->
                                new BillerCallLine(
                                        entity.getCalledAt(),
                                        entity.getOperation(),
                                        entity.getOutcome(),
                                        entity.getFailureCode(),
                                        entity.getExternalReference(),
                                        entity.getAmount() == null
                                                ? null
                                                : entity.getAmount()
                                                        .setScale(2, RoundingMode.UNNECESSARY)
                                                        .toPlainString(),
                                        entity.getDurationMillis()))
                .toList();
    }
}
