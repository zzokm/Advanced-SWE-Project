package com.paylink.payment.fees;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.persistence.WalletEntity;
import com.paylink.accounts.persistence.WalletRepository;
import com.paylink.accounts.service.SystemWalletService;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.PaymentCompletionListener;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class CompletionAccountingTest {

    @Autowired PaymentCompletionListener accounting;
    @Autowired WalletOperations wallet;
    @Autowired WalletRepository wallets;
    @Autowired SystemWalletService systemWallets;
    @Autowired JdbcTemplate jdbc;

    private UUID paymentId;

    /** Tests share one database, so remove the ledger lines this test created. */
    @AfterEach
    void cleanUp() {
        if (paymentId != null) {
            jdbc.update(
                    "delete from ledger_entries where correlation_id = ?", paymentId.toString());
        }
    }

    @Test
    void payLinkKeepsTheFeeAndTheAgentGetsFortyPercentOnce() {
        UUID agentId = UUID.randomUUID();
        UUID agentWallet = wallets.save(new WalletEntity(agentId, "AGENT")).getId();
        UUID payLink = systemWallets.payLinkWalletId();
        BigDecimal before = wallet.getBalances(payLink).available();
        Payment payment =
                new Payment(
                        UUID.randomUUID(), "PAY-1", "key-1", UUID.randomUUID(), UUID.randomUUID(),
                        UUID.randomUUID(), UUID.randomUUID(), agentId,
                        new BigDecimal("350.00"), new BigDecimal("2.50"), new BigDecimal("352.50"),
                        PaymentStatus.COMPLETED, OffsetDateTime.now());

        paymentId = payment.getId();

        accounting.onCompleted(payment);
        accounting.onCompleted(payment);

        assertThat(wallet.getBalances(payLink).available().subtract(before))
                .isEqualByComparingTo("2.50");
        assertThat(wallet.getBalances(agentWallet).available()).isEqualByComparingTo("1.00");
    }
}
