package com.paylink.reconciliation.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** The result of comparing one settlement file. One report per file. */
@Entity
@Table(name = "reconciliation_reports")
public class ReconciliationReportEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false)
    private UUID id;

    @Column(name = "settlement_file_id", nullable = false, unique = true, updatable = false)
    private UUID settlementFileId;

    @Column(name = "matched_count", nullable = false, updatable = false)
    private int matchedCount;

    @Column(name = "difference_count", nullable = false, updatable = false)
    private int differenceCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ReconciliationReportEntity() {}

    public ReconciliationReportEntity(UUID settlementFileId, int matchedCount, int differenceCount) {
        this.settlementFileId = settlementFileId;
        this.matchedCount = matchedCount;
        this.differenceCount = differenceCount;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getSettlementFileId() {
        return settlementFileId;
    }

    public int getMatchedCount() {
        return matchedCount;
    }

    public int getDifferenceCount() {
        return differenceCount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
