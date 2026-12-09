package com.paylink.accounts.domain;

import com.paylink.accounts.api.Balances;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** An append-only list of ledger lines. Balances are always computed from the lines. */
public class Ledger {

    private final List<LedgerLine> lines = new ArrayList<>();

    public void add(LedgerLine line) {
        lines.add(line);
    }

    public Balances balances() {
        return new Balances(sum(Bucket.AVAILABLE), sum(Bucket.HELD));
    }

    private BigDecimal sum(Bucket bucket) {
        return lines.stream()
                .filter(line -> line.bucket() == bucket)
                .map(line -> line.direction() == Direction.CREDIT ? line.amount() : line.amount().negate())
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }
}
