package com.paylink.audit.api;

/**
 * The only way to write the shared audit_log table (ADR-003). The record is written in the
 * caller's transaction, so it is committed or rolled back together with the action it describes.
 */
public interface AuditPort {

    void record(AuditEntry entry);
}
