package com.paylink.config;

/** Roles a caller declares in the X-Actor-Role header (ADR-005). */
public enum Role {
    CUSTOMER,
    AGENT,
    SUPPORT,
    ADMIN
}
