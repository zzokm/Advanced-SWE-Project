package com.paylink.accounts.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.accounts.api.Balances;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class LedgerTest {

    @Test
    void topUpIncreasesAvailableBalance() {
        Ledger ledger = new Ledger();
        ledger.add(new LedgerLine(Bucket.AVAILABLE, Direction.CREDIT, new BigDecimal("500.00")));

        Balances balances = ledger.balances();

        assertThat(balances.available()).isEqualByComparingTo("500.00");
        assertThat(balances.held()).isEqualByComparingTo("0.00");
    }

    @Test
    void holdMovesMoneyFromAvailableToHeld() {
        Ledger ledger = new Ledger();
        ledger.add(new LedgerLine(Bucket.AVAILABLE, Direction.CREDIT, new BigDecimal("500.00")));
        ledger.add(new LedgerLine(Bucket.AVAILABLE, Direction.DEBIT, new BigDecimal("352.50")));
        ledger.add(new LedgerLine(Bucket.HELD, Direction.CREDIT, new BigDecimal("352.50")));

        Balances balances = ledger.balances();

        assertThat(balances.available()).isEqualByComparingTo("147.50");
        assertThat(balances.held()).isEqualByComparingTo("352.50");
    }
}
