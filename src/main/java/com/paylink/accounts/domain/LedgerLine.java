package com.paylink.accounts.domain;

import java.math.BigDecimal;
import java.util.Objects;

/** One line of the ledger: an amount that changes one bucket in one direction. */
public record LedgerLine(Bucket bucket, Direction direction, BigDecimal amount) {

    public LedgerLine {
        Objects.requireNonNull(bucket, "bucket");
        Objects.requireNonNull(direction, "direction");
        Objects.requireNonNull(amount, "amount");
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }
}
