package com.paylink.payment.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Append-only metadata about one biller call. No provider text is stored (FR-20). */
@Entity
@Table(name = "biller_calls")
public class BillerCallEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "payment_id", nullable = false)
    private UUID paymentId;

    @Column(nullable = false)
    private String reference;

    @Column(nullable = false)
    private String operation;

    @Column(nullable = false)
    private String outcome;

    @Column(name = "failure_code")
    private String failureCode;

    @Column(name = "external_reference")
    private String externalReference;

    @Column(precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(name = "duration_millis", nullable = false)
    private int durationMillis;

    @Column(name = "called_at", nullable = false)
    private OffsetDateTime calledAt;

    protected BillerCallEntity() {}

    public BillerCallEntity(
            UUID paymentId,
            String reference,
            String operation,
            String outcome,
            String failureCode,
            String externalReference,
            BigDecimal amount,
            int durationMillis,
            OffsetDateTime calledAt) {
        this.paymentId = paymentId;
        this.reference = reference;
        this.operation = operation;
        this.outcome = outcome;
        this.failureCode = failureCode;
        this.externalReference = externalReference;
        this.amount = amount;
        this.durationMillis = durationMillis;
        this.calledAt = calledAt;
    }

    public UUID getPaymentId() { return paymentId; }
    public String getOperation() { return operation; }
    public String getOutcome() { return outcome; }
    public String getFailureCode() { return failureCode; }
    public String getExternalReference() { return externalReference; }
    public BigDecimal getAmount() { return amount; }
    public int getDurationMillis() { return durationMillis; }
    public OffsetDateTime getCalledAt() { return calledAt; }
}
