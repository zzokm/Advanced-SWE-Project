package com.paylink.fraud.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

/** A temporary block on one customer, created by the velocity rule (FR-19). */
@Entity
@Table(name = "fraud_account_blocks")
public class AccountBlockEntity {

    @Id
    @Column(name = "customer_id")
    private UUID customerId;

    @Column(name = "blocked_until", nullable = false)
    private OffsetDateTime blockedUntil;

    @Column(nullable = false)
    private String reason;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected AccountBlockEntity() {}

    public AccountBlockEntity(UUID customerId, OffsetDateTime blockedUntil, String reason) {
        this.customerId = customerId;
        this.blockedUntil = blockedUntil;
        this.reason = reason;
        this.createdAt = OffsetDateTime.now();
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public OffsetDateTime getBlockedUntil() {
        return blockedUntil;
    }

    public String getReason() {
        return reason;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
