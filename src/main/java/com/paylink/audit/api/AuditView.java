package com.paylink.audit.api;

import java.time.Instant;

/** One audit record, for the support view. */
public record AuditView(
        String actorType, String actorId, String action, String reason, Instant createdAt) {}
