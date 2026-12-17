package com.paylink.reconciliation.domain;

import java.util.UUID;

/** Thrown when a requested reconciliation report does not exist (mapped to HTTP 404). */
public class ReportNotFoundException extends RuntimeException {

    public ReportNotFoundException(UUID reportId) {
        super("Reconciliation report not found: " + reportId);
    }
}
