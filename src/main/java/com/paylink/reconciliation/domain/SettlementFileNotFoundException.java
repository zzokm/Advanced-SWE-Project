package com.paylink.reconciliation.domain;

import java.util.UUID;

public class SettlementFileNotFoundException extends RuntimeException {

    public SettlementFileNotFoundException(UUID settlementFileId) {
        super("Settlement file not found: " + settlementFileId);
    }
}
