package com.paylink.accounts.persistence;

import com.paylink.accounts.domain.Bucket;
import com.paylink.accounts.domain.Direction;
import com.paylink.accounts.domain.EntryType;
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

/** One append-only ledger line. Lines are never updated or deleted. */
@Entity
@Table(name = "ledger_entries")
public class LedgerEntryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "wallet_id", nullable = false)
    private UUID walletId;

    @Column(name = "payment_id")
    private UUID paymentId;

    @Column(name = "hold_id")
    private UUID holdId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false)
    private EntryType entryType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Direction direction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Bucket bucket;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private String reason;

    @Column(name = "actor_type", nullable = false)
    private String actorType;

    @Column(name = "actor_id", nullable = false)
    private String actorId;

    @Column(name = "correlation_id")
    private String correlationId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected LedgerEntryEntity() {}

    public LedgerEntryEntity(
            UUID walletId,
            UUID paymentId,
            UUID holdId,
            EntryType entryType,
            Direction direction,
            Bucket bucket,
            BigDecimal amount,
            String reason,
            String actorType,
            String actorId,
            String correlationId) {
        this.walletId = walletId;
        this.paymentId = paymentId;
        this.holdId = holdId;
        this.entryType = entryType;
        this.direction = direction;
        this.bucket = bucket;
        this.amount = amount;
        this.reason = reason;
        this.actorType = actorType;
        this.actorId = actorId;
        this.correlationId = correlationId;
    }

    public UUID getId() {
        return id;
    }

    public UUID getWalletId() {
        return walletId;
    }

    public EntryType getEntryType() {
        return entryType;
    }

    public Direction getDirection() {
        return direction;
    }

    public Bucket getBucket() {
        return bucket;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public String getReason() {
        return reason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
