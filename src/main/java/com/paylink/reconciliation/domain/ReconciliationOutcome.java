package com.paylink.reconciliation.domain;

/** What the comparison found for one payment (settlement-file-contract.md, FR-26). */
public enum ReconciliationOutcome {
    /** PayLink has the payment as failed, but the biller received it (hard case #7). */
    FAILED_BUT_LISTED,
    /** PayLink completed the payment, but the biller's file does not list it. */
    COMPLETED_NOT_LISTED,
    /** Both sides have the payment, with different amounts. */
    AMOUNT_MISMATCH,
    /** The biller lists a reference PayLink does not know. */
    UNKNOWN_TO_PAYLINK,
    /** An Unknown payment was listed by the biller and is now Completed. */
    UNKNOWN_RESOLVED_COMPLETED,
    /** An Unknown payment was not listed by the biller and is now Failed. */
    UNKNOWN_RESOLVED_FAILED
}
