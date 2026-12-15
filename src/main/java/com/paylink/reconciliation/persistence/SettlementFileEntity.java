package com.paylink.reconciliation.persistence;

import com.paylink.reconciliation.domain.SettlementFileStatus;
import com.paylink.reconciliation.domain.SettlementSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One accepted settlement file per biller and day. */
@Entity
@Table(
        name = "settlement_files",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_settlement_biller_day",
                        columnNames = {"biller_code", "settlement_date"}))
public class SettlementFileEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false)
    private UUID id;

    @Column(name = "biller_code", nullable = false, length = 50, updatable = false)
    private String billerCode;

    @Column(name = "settlement_date", nullable = false, updatable = false)
    private LocalDate settlementDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20, updatable = false)
    private SettlementSource source;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SettlementFileStatus status;

    @Column(name = "row_count", nullable = false, updatable = false)
    private int rowCount;

    @Column(name = "content", nullable = false, updatable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    protected SettlementFileEntity() {}

    public SettlementFileEntity(
            String billerCode,
            LocalDate settlementDate,
            SettlementSource source,
            int rowCount,
            String content) {
        this.billerCode = billerCode;
        this.settlementDate = settlementDate;
        this.source = source;
        this.status = SettlementFileStatus.RECEIVED;
        this.rowCount = rowCount;
        this.content = content;
        this.receivedAt = Instant.now();
    }

    public void markProcessed() {
        this.status = SettlementFileStatus.PROCESSED;
    }

    public UUID getId() {
        return id;
    }

    public String getBillerCode() {
        return billerCode;
    }

    public LocalDate getSettlementDate() {
        return settlementDate;
    }

    public SettlementSource getSource() {
        return source;
    }

    public SettlementFileStatus getStatus() {
        return status;
    }

    public int getRowCount() {
        return rowCount;
    }

    public String getContent() {
        return content;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }
}
