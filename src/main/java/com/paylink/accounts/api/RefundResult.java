package com.paylink.accounts.api;

/** Outcome of crediting an approved refund to the wallet. */
public enum RefundResult {
    /** The full charged amount was credited to the available balance. */
    REFUNDED,
    /** This refund id was already credited. Nothing changed. */
    ALREADY_REFUNDED
}
