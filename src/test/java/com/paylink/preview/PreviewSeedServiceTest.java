package com.paylink.preview;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.TransactionView;
import com.paylink.accounts.service.WalletHistoryService;
import com.paylink.accounts.service.WalletService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class PreviewSeedServiceTest {

    @Autowired private PreviewSeedService previewSeedService;
    @Autowired private WalletService walletService;
    @Autowired private WalletHistoryService historyService;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void reseedsPreviewWalletWithTraceableBalancesAndStaysIsolated() {
        jdbc.execute(
                "CREATE TABLE IF NOT EXISTS billers ("
                        + "id UUID PRIMARY KEY, code VARCHAR(50) NOT NULL UNIQUE, "
                        + "name VARCHAR(255) NOT NULL, protocol VARCHAR(50) NOT NULL, "
                        + "is_active BOOLEAN NOT NULL DEFAULT TRUE)");
        jdbc.execute(
                "CREATE TABLE IF NOT EXISTS services ("
                        + "id UUID PRIMARY KEY, biller_id UUID NOT NULL, "
                        + "name VARCHAR(255) NOT NULL, service_type VARCHAR(50) NOT NULL, "
                        + "min_amount DECIMAL(18,2) NOT NULL, max_amount DECIMAL(18,2) NOT NULL, "
                        + "is_active BOOLEAN NOT NULL DEFAULT TRUE)");
        jdbc.update(
                "MERGE INTO billers (id, code, name, protocol, is_active) KEY(code) VALUES "
                        + "('3f4f3af2-63b5-4ad4-9bb0-000000000001', 'ELECTROCO', 'ElectroCo', 'REST_JSON', TRUE), "
                        + "('3f4f3af2-63b5-4ad4-9bb0-000000000011', 'AQUACO', 'AquaCo', 'SOAP_XML', TRUE), "
                        + "('3f4f3af2-63b5-4ad4-9bb0-000000000021', 'TOPUPNET', 'TopUpNet', 'ASYNC_CALLBACK', TRUE)");
        jdbc.update(
                "MERGE INTO services (id, biller_id, name, service_type, min_amount, max_amount, is_active) KEY(id) VALUES "
                        + "('3f4f3af2-63b5-4ad4-9bb0-000000000002', '3f4f3af2-63b5-4ad4-9bb0-000000000001', 'Electricity bill', 'ELECTRICITY', 5.00, 10000.00, TRUE), "
                        + "('3f4f3af2-63b5-4ad4-9bb0-000000000012', '3f4f3af2-63b5-4ad4-9bb0-000000000011', 'Water bill', 'WATER', 5.00, 10000.00, TRUE), "
                        + "('3f4f3af2-63b5-4ad4-9bb0-000000000022', '3f4f3af2-63b5-4ad4-9bb0-000000000021', 'Mobile top-up', 'MOBILE_TOPUP', 1.00, 10000.00, TRUE)");

        PreviewAccountView account = previewSeedService.reseedPreviewWallet();
        assertThat(account.customerId()).isEqualTo(PreviewSeedService.PREVIEW_CUSTOMER_ID);
        assertThat(account.walletId()).isEqualTo(PreviewSeedService.PREVIEW_WALLET_ID);
        assertThat(account.preview()).isTrue();

        Balances balances = walletService.getBalances(account.walletId());
        assertThat(balances.available()).isEqualByComparingTo(new BigDecimal("25793.75"));
        assertThat(balances.held()).isEqualByComparingTo(new BigDecimal("1713.75"));

        List<TransactionView> page1 = historyService.history(account.walletId(), 0, 50);
        assertThat(page1).hasSize(24);

        // Mutate preview wallet with a top-up, then verify reseed restores exact baseline
        walletService.credit(
                account.walletId(), new BigDecimal("500.00"), "TOP_UP", "PRV-MUTATE-TEST");
        assertThat(walletService.getBalances(account.walletId()).available())
                .isEqualByComparingTo(new BigDecimal("26293.75"));

        previewSeedService.reseedPreviewWallet();
        assertThat(walletService.getBalances(account.walletId()).available())
                .isEqualByComparingTo(new BigDecimal("25793.75"));
    }
}
