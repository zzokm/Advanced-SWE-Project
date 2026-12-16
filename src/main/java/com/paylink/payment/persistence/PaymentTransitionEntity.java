package com.paylink.payment.persistence;

import com.paylink.payment.domain.PaymentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Append-only record of one payment state change (FR-20 criterion 2). */
@Entity
@Table(name = "payment_state_transitions")
public class PaymentTransitionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "payment_id", nullable = false)
    private UUID paymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_state")
    private PaymentStatus fromState;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_state", nullable = false)
    private PaymentStatus toState;

    @Column(nullable = false)
    private String reason;

    @Column(name = "occurred_at", nullable = false)
    private OffsetDateTime occurredAt;

    protected PaymentTransitionEntity() {}

    public PaymentTransitionEntity(
            UUID paymentId,
            PaymentStatus fromState,
            PaymentStatus toState,
            String reason,
            OffsetDateTime occurredAt) {
        this.paymentId = paymentId;
        this.fromState = fromState;
        this.toState = toState;
        this.reason = reason;
        this.occurredAt = occurredAt;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public PaymentStatus getFromState() {
        return fromState;
    }

    public PaymentStatus getToState() {
        return toState;
    }

    public String getReason() {
        return reason;
    }

    public OffsetDateTime getOccurredAt() {
        return occurredAt;
    }
}
