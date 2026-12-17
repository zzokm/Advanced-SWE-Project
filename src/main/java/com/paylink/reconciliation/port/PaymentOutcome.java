package com.paylink.reconciliation.port;

/** A payment as Reconciliation needs to see it. FAILED includes refunded and rejected payments. */
public enum PaymentOutcome {
    COMPLETED,
    FAILED,
    UNKNOWN,
    /** Not decided yet (initiated, funds held or sent to the biller). Left for a later run. */
    IN_PROGRESS
}
