package com.paylink.reconciliation.domain;

import java.util.UUID;

/** Thrown when a referenced settlement file cannot be found in persistence. */
public class SettlementFileNotFoundException extends RuntimeException {

    public SettlementFileNotFoundException(UUID settlementFileId) {
        super("Settlement file not found: " + settlementFileId);
    }
}
