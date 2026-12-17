package com.paylink.accounts.domain;

/** Why a ledger line was written. */
public enum EntryType {
    TOP_UP,
    REFUND,
    COMMISSION_CREDIT,
    FEE_INCOME,
    HOLD_CREATED,
    HOLD_RELEASED,
    HOLD_CAPTURED
}
