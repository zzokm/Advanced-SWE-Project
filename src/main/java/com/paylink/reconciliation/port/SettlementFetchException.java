package com.paylink.reconciliation.port;

/** The settlement file of a biller could not be fetched. */
public class SettlementFetchException extends RuntimeException {

    public SettlementFetchException(String message) {
        super(message);
    }

    public SettlementFetchException(String message, Throwable cause) {
        super(message, cause);
    }
}
