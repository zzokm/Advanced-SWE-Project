package com.paylink.accounts.api;

/** Outcome of asking the wallet to reserve money for a payment. */
public enum HoldResult {
    /** The money was moved from available to held. */
    HELD,
    /** The available balance does not cover the amount. Nothing changed. */
    INSUFFICIENT_FUNDS
}
