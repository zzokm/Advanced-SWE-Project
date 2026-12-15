package com.paylink.reconciliation.domain;

import java.util.UUID;

public class ReportNotFoundException extends RuntimeException {

    public ReportNotFoundException(UUID reportId) {
        super("Reconciliation report not found: " + reportId);
    }
}
