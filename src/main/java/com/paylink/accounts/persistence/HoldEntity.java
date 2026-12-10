package com.paylink.accounts.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Money reserved for one payment. Status moves ACTIVE to RELEASED or CAPTURED, once. */
@Entity
@Table(name = "holds")
public class HoldEntity {

    public static final String ACTIVE = "ACTIVE";
    public static final String RELEASED = "RELEASED";
    public static final String CAPTURED = "CAPTURED";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "wallet_id", nullable = false)
    private UUID walletId;

    @Column(name = "payment_id", nullable = false)
    private UUID paymentId;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private String status = ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "released_at")
    private OffsetDateTime releasedAt;

    @Column(name = "captured_at")
    private OffsetDateTime capturedAt;

    protected HoldEntity() {}

    public HoldEntity(UUID walletId, UUID paymentId, BigDecimal amount) {
        this.walletId = walletId;
        this.paymentId = paymentId;
        this.amount = amount;
        this.createdAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getWalletId() {
        return walletId;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getStatus() {
        return status;
    }

    public OffsetDateTime getReleasedAt() {
        return releasedAt;
    }

    public OffsetDateTime getCapturedAt() {
        return capturedAt;
    }

    public void markReleased() {
        this.status = RELEASED;
        this.releasedAt = OffsetDateTime.now();
    }

    public void markCaptured() {
        this.status = CAPTURED;
        this.capturedAt = OffsetDateTime.now();
    }
}
