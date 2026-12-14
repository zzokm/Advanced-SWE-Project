package com.paylink.audit.api;

import com.paylink.config.Actor;
import com.paylink.config.ActorContext;
import java.util.Objects;
import java.util.UUID;

/**
 * One audit record: who did what to which entity, and why (FR-25).
 *
 * <p>{@code entityId} is required by the audit_log table. For something without its own id, such
 * as a configuration key, use the id of the row that holds it.
 */
public record AuditEntry(
        String actorType,
        String actorId,
        String action,
        String entityType,
        UUID entityId,
        String reason,
        String metadata) {

    public AuditEntry {
        Objects.requireNonNull(actorType, "actorType");
        Objects.requireNonNull(actorId, "actorId");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(entityId, "entityId");
    }

    /** Uses the actor of the current request (ADR-005), or SYSTEM when there is none. */
    public static AuditEntry byCurrentActor(
            String action, String entityType, UUID entityId, String reason) {
        Actor actor = ActorContext.current().orElse(null);
        if (actor == null) {
            return bySystem(action, entityType, entityId, reason);
        }
        return new AuditEntry(
                actor.role().name(), actor.id(), action, entityType, entityId, reason, null);
    }

    /** For work with no request behind it, such as a scheduled retry. */
    public static AuditEntry bySystem(
            String action, String entityType, UUID entityId, String reason) {
        return new AuditEntry("SYSTEM", "system", action, entityType, entityId, reason, null);
    }

    public AuditEntry withMetadata(String newMetadata) {
        return new AuditEntry(
                actorType, actorId, action, entityType, entityId, reason, newMetadata);
    }
}
