package com.paylink.reconciliation.domain;

/** The settlement file is empty or malformed (FR-26, criterion 6). Nothing is stored or changed. */
public class InvalidSettlementFileException extends RuntimeException {

    public InvalidSettlementFileException(String message) {
        super(message);
    }
}
