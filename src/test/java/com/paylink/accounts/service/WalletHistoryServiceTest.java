package com.paylink.accounts.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.accounts.api.TransactionView;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.persistence.WalletEntity;
import com.paylink.accounts.persistence.WalletRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.paylink.audit.service.AuditService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest(
        properties = {
            "spring.flyway.enabled=false",
            "spring.jpa.hibernate.ddl-auto=create-drop"
        })
@Import({WalletHistoryService.class, WalletService.class, AuditService.class})
class WalletHistoryServiceTest {

    @Autowired WalletHistoryService history;
    @Autowired WalletOperations wallet;
    @Autowired WalletRepository wallets;

    UUID walletId;

    @BeforeEach
    void createWallet() {
        walletId = wallets.save(new WalletEntity(UUID.randomUUID(), "CUSTOMER")).getId();
    }

    @Test
    void emptyWalletHasEmptyHistory() {
        assertThat(history.history(walletId, 0, 20)).isEmpty();
    }

    @Test
    void historyShowsOneLinePerBusinessEvent() {
        wallet.credit(walletId, new BigDecimal("500.00"), "TOP_UP", "topup-1");
        wallet.hold(walletId, UUID.randomUUID(), new BigDecimal("352.50"));

        List<TransactionView> lines = history.history(walletId, 0, 20);

        assertThat(lines).extracting(TransactionView::type).containsExactlyInAnyOrder("TOP_UP", "HOLD_CREATED");
    }

    @Test
    void aFinalChargeAppearsInTheHistory() {
        UUID paymentId = UUID.randomUUID();
        wallet.credit(walletId, new BigDecimal("500.00"), "TOP_UP", "topup-1");
        wallet.hold(walletId, paymentId, new BigDecimal("352.50"));
        wallet.charge(paymentId);

        List<TransactionView> lines = history.history(walletId, 0, 20);

        assertThat(lines)
                .extracting(TransactionView::type)
                .containsExactlyInAnyOrder("TOP_UP", "HOLD_CREATED", "HOLD_CAPTURED");
    }

    @Test
    void pageSizeLimitsTheResult() {
        wallet.credit(walletId, new BigDecimal("10.00"), "TOP_UP", "a");
        wallet.credit(walletId, new BigDecimal("10.00"), "TOP_UP", "b");
        wallet.credit(walletId, new BigDecimal("10.00"), "TOP_UP", "c");

        assertThat(history.history(walletId, 0, 2)).hasSize(2);
        assertThat(history.history(walletId, 1, 2)).hasSize(1);
    }

    @Test
    void unknownWalletIsReported() {
        assertThatThrownBy(() -> history.history(UUID.randomUUID(), 0, 20))
                .isInstanceOf(WalletNotFoundException.class);
    }
}
