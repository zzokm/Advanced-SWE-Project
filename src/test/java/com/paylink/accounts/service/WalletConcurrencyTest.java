package com.paylink.accounts.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.accounts.api.HoldResult;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.persistence.WalletEntity;
import com.paylink.accounts.persistence.WalletRepository;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Hard case #4: two payments at the same moment, money for only one. */
@SpringBootTest
class WalletConcurrencyTest {

    @Autowired WalletOperations wallet;
    @Autowired WalletRepository wallets;

    @Test
    void onlyOneOfTwoSimultaneousHoldsSucceeds() throws Exception {
        UUID walletId = wallets.save(new WalletEntity(UUID.randomUUID(), "CUSTOMER")).getId();
        wallet.credit(walletId, new BigDecimal("400.00"), "TOP_UP", "seed-" + walletId);

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<HoldResult> first = pool.submit(() -> holdAfter(start, walletId));
            Future<HoldResult> second = pool.submit(() -> holdAfter(start, walletId));
            start.countDown();

            assertThat(
                            java.util.List.of(
                                    first.get(10, TimeUnit.SECONDS),
                                    second.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(HoldResult.HELD, HoldResult.INSUFFICIENT_FUNDS);
        } finally {
            pool.shutdownNow();
        }
        assertThat(wallet.getBalances(walletId).available()).isEqualByComparingTo("47.50");
        assertThat(wallet.getBalances(walletId).held()).isEqualByComparingTo("352.50");
    }

    private HoldResult holdAfter(CountDownLatch start, UUID walletId) throws InterruptedException {
        start.await();
        return wallet.hold(walletId, UUID.randomUUID(), new BigDecimal("352.50"));
    }
}
