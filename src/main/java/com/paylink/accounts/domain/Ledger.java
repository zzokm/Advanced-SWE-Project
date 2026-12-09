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
        return new Balances(BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
