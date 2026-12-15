package com.paylink.reconciliation.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One report in a list (FR-26, criterion 8). */
public record ReportSummaryView(
        UUID reportId,
        UUID settlementId,
        String billerCode,
        LocalDate settlementDate,
        int matchedCount,
        int differenceCount,
        Instant createdAt) {}
