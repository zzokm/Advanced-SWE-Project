package com.paylink.notifications.inbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customer_workspace_sessions")
public class WorkspaceSession {
    @Id
    @Column(name = "token_hash", length = 64)
    private String tokenHash;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected WorkspaceSession() {}

    public WorkspaceSession(String tokenHash, UUID customerId, Instant expiresAt) {
        this.tokenHash = tokenHash;
        this.customerId = customerId;
        this.expiresAt = expiresAt;
    }

    public UUID getCustomerId() { return customerId; }
    public Instant getExpiresAt() { return expiresAt; }
}
