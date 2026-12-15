package com.paylink.reconciliation.service;

import com.paylink.reconciliation.domain.SettlementFileStatus;
import java.time.LocalDate;
import java.util.UUID;

/** Outcome of an import. {@code created} is false when the biller and day were already stored. */
public record SettlementImportResult(
        UUID settlementId,
        String billerCode,
        LocalDate settlementDate,
        int rowCount,
        SettlementFileStatus status,
        boolean created) {}
