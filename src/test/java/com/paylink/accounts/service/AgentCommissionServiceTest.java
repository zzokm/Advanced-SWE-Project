package com.paylink.accounts.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.persistence.WalletEntity;
import com.paylink.accounts.persistence.WalletRepository;
import com.paylink.fees.config.FeesConfiguration;
import com.paylink.fees.service.CommissionService;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.paylink.audit.service.AuditService;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest(
        properties = {
            "spring.flyway.enabled=false",
            "spring.jpa.hibernate.ddl-auto=create-drop"
        })
@Import({
    AgentCommissionService.class,
    AuditService.class,
    CommissionService.class,
    FeesConfiguration.class,
    WalletService.class
})
class AgentCommissionServiceTest {

    @Autowired AgentCommissionService service;
    @Autowired WalletOperations wallet;
    @Autowired WalletRepository wallets;

    UUID agentWalletId;

    @BeforeEach
    void createAgentWallet() {
        agentWalletId = wallets.save(new WalletEntity(UUID.randomUUID(), "AGENT")).getId();
    }

    @Test
    void agentIsPaidFortyPercentOfTheFee() {
        BigDecimal paid =
                service.creditCommission(agentWalletId, UUID.randomUUID(), new BigDecimal("2.50"));

        assertThat(paid).isEqualByComparingTo("1.00");
        assertThat(wallet.getBalances(agentWalletId).available()).isEqualByComparingTo("1.00");
    }

    @Test
    void theSamePaymentPaysCommissionOnlyOnce() {
        UUID paymentId = UUID.randomUUID();

        service.creditCommission(agentWalletId, paymentId, new BigDecimal("2.50"));
        service.creditCommission(agentWalletId, paymentId, new BigDecimal("2.50"));

        assertThat(wallet.getBalances(agentWalletId).available()).isEqualByComparingTo("1.00");
    }

    @Test
    void aFreePaymentPaysNoCommission() {
        BigDecimal paid =
                service.creditCommission(agentWalletId, UUID.randomUUID(), new BigDecimal("0.00"));

        assertThat(paid).isEqualByComparingTo("0.00");
        assertThat(wallet.getBalances(agentWalletId).available()).isEqualByComparingTo("0.00");
    }
}
