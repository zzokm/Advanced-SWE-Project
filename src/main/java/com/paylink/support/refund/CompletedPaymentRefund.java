package com.paylink.support.refund;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "completed_payment_refunds")
public class CompletedPaymentRefund {
    public enum Status { REQUESTED, APPROVED, REJECTED }
    @Id private UUID id;
    @Column(name = "payment_id", nullable = false, unique = true) private UUID paymentId;
    @Column(name = "customer_id", nullable = false) private UUID customerId;
    @Column(name = "payment_reference", nullable = false, length = 100) private String paymentReference;
    @Column(nullable = false, precision = 18, scale = 2) private BigDecimal amount;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Status status;
    @Column(nullable = false, length = 500) private String reason;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "decided_at") private Instant decidedAt;
    @Column(name = "decided_by") private String decidedBy;
    @Column(name = "decision_reason", length = 500) private String decisionReason;
    protected CompletedPaymentRefund() {}
    public CompletedPaymentRefund(UUID paymentId, UUID customerId, String paymentReference, BigDecimal amount, String reason) {
        this.id = UUID.randomUUID(); this.paymentId = paymentId; this.customerId = customerId;
        this.paymentReference = paymentReference; this.amount = amount; this.reason = reason; this.status = Status.REQUESTED; this.createdAt = Instant.now();
    }
    public void decide(Status status, String actor, String reason) {
        this.status = status; this.decidedBy = actor; this.decisionReason = reason; this.decidedAt = Instant.now();
    }
    public UUID getId() { return id; }
    public UUID getPaymentId() { return paymentId; }
    public UUID getCustomerId() { return customerId; }
    public String getPaymentReference() { return paymentReference; }
    public BigDecimal getAmount() { return amount; }
    public Status getStatus() { return status; }
    public String getReason() { return reason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public String getDecidedBy() { return decidedBy; }
    public String getDecisionReason() { return decisionReason; }
}
