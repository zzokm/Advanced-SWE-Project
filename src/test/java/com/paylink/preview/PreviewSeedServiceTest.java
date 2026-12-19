package com.paylink.preview;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.TransactionView;
import com.paylink.accounts.service.WalletHistoryService;
import com.paylink.accounts.service.WalletService;
import com.paylink.payment.fees.AccountingRecoveryJob;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
    @Autowired private AccountingRecoveryJob accountingRecovery;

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

        List<UUID> createdBillerIds = new ArrayList<>();
        List<UUID> createdServiceIds = new ArrayList<>();

        try {
            ensureBillerAndService(
                    "3f4f3af2-63b5-4ad4-9bb0-000000000001",
                    "ELECTROCO",
                    "ElectroCo",
                    "REST_JSON",
                    "3f4f3af2-63b5-4ad4-9bb0-000000000002",
                    "Electricity bill",
                    "ELECTRICITY",
                    new BigDecimal("5.00"),
                    createdBillerIds,
                    createdServiceIds);
            ensureBillerAndService(
                    "3f4f3af2-63b5-4ad4-9bb0-000000000011",
                    "AQUACO",
                    "AquaCo",
                    "SOAP_XML",
                    "3f4f3af2-63b5-4ad4-9bb0-000000000012",
                    "Water bill",
                    "WATER",
                    new BigDecimal("5.00"),
                    createdBillerIds,
                    createdServiceIds);
            ensureBillerAndService(
                    "3f4f3af2-63b5-4ad4-9bb0-000000000021",
                    "TOPUPNET",
                    "TopUpNet",
                    "ASYNC_CALLBACK",
                    "3f4f3af2-63b5-4ad4-9bb0-000000000022",
                    "Mobile top-up",
                    "MOBILE_TOPUP",
                    new BigDecimal("1.00"),
                    createdBillerIds,
                    createdServiceIds);

            PreviewAccountView account = previewSeedService.reseedPreviewWallet();
            assertThat(account.customerId()).isEqualTo(PreviewSeedService.PREVIEW_CUSTOMER_ID);
            assertThat(account.walletId()).isEqualTo(PreviewSeedService.PREVIEW_WALLET_ID);
            assertThat(account.preview()).isTrue();

            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payments p WHERE p.wallet_id = ? AND "
                    + "(SELECT COUNT(*) FROM payment_state_transitions t WHERE t.payment_id = p.id) <> CASE WHEN p.state = 'REFUNDED' THEN 5 ELSE 4 END",
                    Integer.class, account.walletId())).isZero();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payments p JOIN notification_messages n "
                    + "ON n.payment_id = p.id AND n.customer_id = p.customer_id WHERE p.wallet_id = ? "
                    + "AND n.body LIKE CONCAT('%', p.reference, '%')", Integer.class, account.walletId())).isEqualTo(11);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payments p JOIN biller_calls b "
                    + "ON b.payment_id = p.id AND b.reference = p.reference AND b.amount = p.bill_amount "
                    + "WHERE p.wallet_id = ?", Integer.class, account.walletId())).isEqualTo(11);

            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification_messages WHERE customer_id = ? AND read_at IS NOT NULL",
                    Integer.class, account.customerId())).isPositive();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM ledger_entries l JOIN notification_messages n "
                    + "ON n.event_id = l.id AND n.customer_id = ? WHERE l.wallet_id = ? AND l.entry_type = 'TOP_UP' "
                    + "AND n.body LIKE CONCAT('%', l.correlation_id, '%')", Integer.class, account.customerId(), account.walletId())).isEqualTo(4);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payments WHERE wallet_id = ? AND reference LIKE '%UNK%'",
                    Integer.class, account.walletId())).isZero();

            Balances balances = walletService.getBalances(account.walletId());
            assertThat(balances.available()).isEqualByComparingTo(new BigDecimal("25793.75"));
            assertThat(balances.held()).isEqualByComparingTo(new BigDecimal("1713.75"));

            List<TransactionView> page1 = historyService.history(account.walletId(), 0, 50);
            assertThat(page1).hasSize(24);

            // Synthetic preview payments must never produce live fee accounting.
            accountingRecovery.recover();
            assertThat(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM ledger_entries l JOIN payments p "
                            + "ON l.correlation_id = CAST(p.id AS VARCHAR) "
                            + "WHERE p.wallet_id = ? AND l.entry_type = 'FEE_INCOME'",
                    Integer.class, account.walletId())).isZero();

            // Mutate preview wallet with a top-up, then verify reseed restores exact baseline
            walletService.credit(
                    account.walletId(), new BigDecimal("500.00"), "TOP_UP", "PRV-MUTATE-TEST");
            assertThat(walletService.getBalances(account.walletId()).available())
                    .isEqualByComparingTo(new BigDecimal("26293.75"));

            // Real payments can accumulate history and biller calls before a redeploy.
            UUID paymentId = jdbc.queryForObject(
                    "SELECT id FROM payments WHERE wallet_id = ? ORDER BY reference LIMIT 1",
                    UUID.class, account.walletId());
            jdbc.update(
                    "INSERT INTO payment_state_transitions (id, payment_id, to_state, reason, occurred_at) "
                            + "VALUES (?, ?, 'COMPLETED', 'test history', CURRENT_TIMESTAMP)",
                    UUID.randomUUID(), paymentId);
            jdbc.update(
                    "INSERT INTO biller_calls (id, payment_id, reference, operation, outcome, duration_millis, called_at) "
                            + "VALUES (?, ?, 'test', 'PAY', 'SUCCESS', 1, CURRENT_TIMESTAMP)",
                    UUID.randomUUID(), paymentId);
            previewSeedService.reseedPreviewWallet();
            assertThat(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM payment_state_transitions WHERE payment_id = ? AND reason = 'test history'",
                    Integer.class, paymentId)).isZero();
            assertThat(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM biller_calls WHERE payment_id = ? AND reference = 'test'",
                    Integer.class, paymentId)).isZero();
            assertThat(walletService.getBalances(account.walletId()).available())
                    .isEqualByComparingTo(new BigDecimal("25793.75"));
        } finally {
            jdbc.update(
                    "DELETE FROM audit_log WHERE actor_id = ? OR entity_id IN (?, ?)",
                    PreviewSeedService.SEED_ACTOR_ID,
                    PreviewSeedService.PREVIEW_CUSTOMER_ID,
                    PreviewSeedService.PREVIEW_WALLET_ID);
            jdbc.update("DELETE FROM notification_messages WHERE customer_id = ?", PreviewSeedService.PREVIEW_CUSTOMER_ID);
            jdbc.update(
                    "DELETE FROM verification_requests WHERE customer_id = ?",
                    PreviewSeedService.PREVIEW_CUSTOMER_ID);
            jdbc.update(
                    "DELETE FROM fraud_account_blocks WHERE customer_id = ?",
                    PreviewSeedService.PREVIEW_CUSTOMER_ID);
            jdbc.update(
                    "DELETE FROM ledger_entries WHERE wallet_id = ?",
                    PreviewSeedService.PREVIEW_WALLET_ID);
            jdbc.update(
                    "DELETE FROM holds WHERE wallet_id = ?", PreviewSeedService.PREVIEW_WALLET_ID);
            jdbc.update(
                    "DELETE FROM payment_state_transitions WHERE payment_id IN "
                            + "(SELECT id FROM payments WHERE wallet_id = ?)",
                    PreviewSeedService.PREVIEW_WALLET_ID);
            jdbc.update(
                    "DELETE FROM biller_calls WHERE payment_id IN "
                            + "(SELECT id FROM payments WHERE wallet_id = ?)",
                    PreviewSeedService.PREVIEW_WALLET_ID);
            jdbc.update(
                    "DELETE FROM payments WHERE wallet_id = ?",
                    PreviewSeedService.PREVIEW_WALLET_ID);
            jdbc.update("DELETE FROM wallets WHERE id = ?", PreviewSeedService.PREVIEW_WALLET_ID);
            jdbc.update(
                    "DELETE FROM customers WHERE id = ?", PreviewSeedService.PREVIEW_CUSTOMER_ID);
            for (UUID serviceId : createdServiceIds) {
                jdbc.update("DELETE FROM services WHERE id = ?", serviceId);
            }
            for (UUID billerId : createdBillerIds) {
                jdbc.update("DELETE FROM billers WHERE id = ?", billerId);
            }
        }
    }

    private void ensureBillerAndService(
            String defaultBillerId,
            String code,
            String name,
            String protocol,
            String defaultServiceId,
            String serviceName,
            String serviceType,
            BigDecimal minAmount,
            List<UUID> createdBillerIds,
            List<UUID> createdServiceIds) {
        List<UUID> existingBillers =
                jdbc.query(
                        "SELECT id FROM billers WHERE code = ?",
                        (rs, i) -> UUID.fromString(rs.getString("id")),
                        code);
        UUID billerId;
        if (existingBillers.isEmpty()) {
            billerId = UUID.fromString(defaultBillerId);
            jdbc.update(
                    "INSERT INTO billers (id, code, name, protocol, is_active) VALUES (?, ?, ?, ?, TRUE)",
                    billerId,
                    code,
                    name,
                    protocol);
            createdBillerIds.add(billerId);
        } else {
            billerId = existingBillers.getFirst();
        }

        Integer serviceCount =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM services WHERE biller_id = ? AND is_active = TRUE",
                        Integer.class,
                        billerId);
        if (serviceCount == null || serviceCount == 0) {
            UUID serviceId = UUID.fromString(defaultServiceId);
            jdbc.update(
                    "INSERT INTO services (id, biller_id, name, service_type, min_amount, max_amount, is_active) "
                            + "VALUES (?, ?, ?, ?, ?, 10000.00, TRUE)",
                    serviceId,
                    billerId,
                    serviceName,
                    serviceType,
                    minAmount);
            createdServiceIds.add(serviceId);
        }
    }
}
