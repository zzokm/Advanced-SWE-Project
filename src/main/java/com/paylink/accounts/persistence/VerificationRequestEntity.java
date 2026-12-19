package com.paylink.accounts.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A customer's request to be verified. It is decided once: approved or rejected. */
@Entity
@Table(name = "verification_requests")
public class VerificationRequestEntity {

    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(nullable = false)
    private String status = PENDING;

    @Column(name = "document_ref", nullable = false)
    private String documentRef;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "decided_by")
    private String decidedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "decided_at")
    private Instant decidedAt;

    protected VerificationRequestEntity() {}

    public VerificationRequestEntity(UUID customerId, String documentRef) {
        this.customerId = customerId;
        this.documentRef = documentRef;
    }

    public String getDocumentRef() { return documentRef; }

    public Instant getCreatedAt() { return createdAt; }

    public UUID getId() {
        return id;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getStatus() {
        return status;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public void approve(String adminId) {
        this.status = APPROVED;
        this.decidedBy = adminId;
        this.decidedAt = Instant.now();
    }

    public void reject(String adminId, String reason) {
        this.status = REJECTED;
        this.decidedBy = adminId;
        this.rejectionReason = reason;
        this.decidedAt = Instant.now();
    }
}
