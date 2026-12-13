/**
 * Audit module (owner: Member D).
 *
 * <p>Single entry point for writing the shared {@code audit_log} table (FR-25): who, when, what
 * and why, written in the caller's transaction. Other modules record money movements and admin
 * actions through the audit port and never write the table directly (ADR-003).
 */
package com.paylink.audit;
