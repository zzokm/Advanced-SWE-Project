package com.paylink.payment.fees;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.persistence.WalletEntity;
import com.paylink.accounts.persistence.WalletRepository;
import com.paylink.accounts.service.SystemWalletService;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** A completed payment whose fee accounting failed is repaired later, and never paid twice. */
@SpringBootTest
class AccountingRecoveryJobTest {

    @Autowired AccountingRecoveryJob job;
    @Autowired PaymentRepositoryPort payments;
    @Autowired WalletOperations wallet;
    @Autowired WalletRepository wallets;
    @Autowired SystemWalletService systemWallets;
    @Autowired JdbcTemplate jdbc;

    private final List<UUID> createdPayments = new ArrayList<>();

    /** Tests share one database, so remove the payments and ledger lines this test created. */
    @AfterEach
    void cleanUp() {
        for (UUID id : createdPayments) {
            jdbc.update("delete from ledger_entries where correlation_id = ?", id.toString());
            jdbc.update("delete from payments where id = ?", id);
        }
        createdPayments.clear();
    }

    @Test
    void repairsPaymentWhoseAccountingNeverRan() {
        UUID agentId = UUID.randomUUID();
        UUID agentWallet = wallets.save(new WalletEntity(agentId, "AGENT")).getId();
        UUID payLink = systemWallets.payLinkWalletId();
        BigDecimal payLinkBefore = wallet.getBalances(payLink).available();
        payments.save(completedPayment(agentId));

        job.recover();
        job.recover();

        assertThat(wallet.getBalances(payLink).available().subtract(payLinkBefore))
                .isEqualByComparingTo("2.50");
        assertThat(wallet.getBalances(agentWallet).available()).isEqualByComparingTo("1.00");
    }

    @Test
    void paysOnlyTheMissingCommissionWhenFeeIncomeWasAlreadyRecorded() {
        UUID agentId = UUID.randomUUID();
        UUID agentWallet = wallets.save(new WalletEntity(agentId, "AGENT")).getId();
        UUID payLink = systemWallets.payLinkWalletId();
        Payment payment = completedPayment(agentId);
        payments.save(payment);
        wallet.credit(payLink, payment.getFeeAmount(), "FEE_INCOME", payment.getId().toString());
        BigDecimal payLinkBefore = wallet.getBalances(payLink).available();

        job.recover();

        assertThat(wallet.getBalances(payLink).available()).isEqualByComparingTo(payLinkBefore);
        assertThat(wallet.getBalances(agentWallet).available()).isEqualByComparingTo("1.00");
    }

    @Test
    void oneStuckPaymentDoesNotBlockTheOthers() {
        UUID unknownAgent = UUID.randomUUID();
        UUID goodAgent = UUID.randomUUID();
        UUID goodWallet = wallets.save(new WalletEntity(goodAgent, "AGENT")).getId();
        payments.save(completedPayment(unknownAgent));
        payments.save(completedPayment(goodAgent));

        job.recover();

        assertThat(wallet.getBalances(goodWallet).available()).isEqualByComparingTo("1.00");
    }

    private Payment completedPayment(UUID agentId) {
        UUID id = UUID.randomUUID();
        createdPayments.add(id);
        return new Payment(
                id,
                "PAY-" + id,
                "key-" + id,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                agentId,
                new BigDecimal("350.00"),
                new BigDecimal("2.50"),
                new BigDecimal("352.50"),
                PaymentStatus.COMPLETED,
                OffsetDateTime.now());
    }
}
