package com.paylink.reconciliation.persistence;

import com.paylink.reconciliation.domain.ReconciliationOutcome;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** One difference found in a report. */
@Entity
@Table(name = "reconciliation_items")
public class ReconciliationItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false)
    private UUID id;

    @Column(name = "report_id", nullable = false, updatable = false)
    private UUID reportId;

    @Column(name = "payment_reference", nullable = false, length = 100, updatable = false)
    private String paymentReference;

    @Column(name = "payment_id", updatable = false)
    private UUID paymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 40, updatable = false)
    private ReconciliationOutcome outcome;

    @Column(name = "expected_amount", precision = 18, scale = 2, updatable = false)
    private BigDecimal expectedAmount;

    @Column(name = "listed_amount", precision = 18, scale = 2, updatable = false)
    private BigDecimal listedAmount;

    @Column(name = "detail", length = 500, updatable = false)
    private String detail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ReconciliationItemEntity() {}

    public ReconciliationItemEntity(
            UUID reportId,
            String paymentReference,
            UUID paymentId,
            ReconciliationOutcome outcome,
            BigDecimal expectedAmount,
            BigDecimal listedAmount,
            String detail) {
        this.reportId = reportId;
        this.paymentReference = paymentReference;
        this.paymentId = paymentId;
        this.outcome = outcome;
        this.expectedAmount = expectedAmount;
        this.listedAmount = listedAmount;
        this.detail = detail;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getReportId() {
        return reportId;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public ReconciliationOutcome getOutcome() {
        return outcome;
    }

    public BigDecimal getExpectedAmount() {
        return expectedAmount;
    }

    public BigDecimal getListedAmount() {
        return listedAmount;
    }

    public String getDetail() {
        return detail;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
