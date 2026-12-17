package com.paylink.audit.api;

import java.time.Instant;
import java.util.UUID;

/** Full read-only view of an audit_log row for Admin audit search (FR-25). */
public record AuditRecordView(
        UUID id,
        String actorType,
        String actorId,
        String action,
        String entityType,
        UUID entityId,
        String reason,
        String metadata,
        Instant createdAt) {}
