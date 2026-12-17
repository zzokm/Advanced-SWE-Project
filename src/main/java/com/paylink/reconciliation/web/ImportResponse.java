package com.paylink.reconciliation.web;

import java.time.LocalDate;
import java.util.UUID;

/** Result of an import. {@code reportId} is null until the file has been compared. */
public record ImportResponse(
        UUID settlementId,
        String billerCode,
        LocalDate settlementDate,
        int rowCount,
        String status,
        UUID reportId) {}
