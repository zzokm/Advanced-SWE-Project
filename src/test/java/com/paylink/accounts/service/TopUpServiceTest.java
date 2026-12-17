package com.paylink.accounts.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.persistence.WalletEntity;
import com.paylink.accounts.persistence.WalletRepository;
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
@Import({TopUpService.class, WalletService.class, AuditService.class})
class TopUpServiceTest {

    @Autowired TopUpService service;
    @Autowired WalletOperations wallet;
    @Autowired WalletRepository wallets;

    UUID walletId;

    @BeforeEach
    void createWallet() {
        walletId = wallets.save(new WalletEntity(UUID.randomUUID(), "CUSTOMER")).getId();
    }

    @Test
    void approvedCardTopUpCreditsTheWallet() {
        Balances balances =
                service.topUp(walletId, new BigDecimal("200.00"), "CARD", "ref-1", "tok_ok", null);

        assertThat(balances.available()).isEqualByComparingTo("200.00");
    }

    @Test
    void declinedCardDoesNotCreditTheWallet() {
        assertThatThrownBy(
                        () ->
                                service.topUp(
                                        walletId,
                                        new BigDecimal("200.00"),
                                        "CARD",
                                        "ref-1",
                                        "DECLINED",
                                        null))
                .isInstanceOf(TopUpDeclinedException.class);

        assertThat(wallet.getBalances(walletId).available()).isEqualByComparingTo("0.00");
    }

    @Test
    void agentCashNeedsTheAgentConfirmation() {
        assertThatThrownBy(
                        () ->
                                service.topUp(
                                        walletId,
                                        new BigDecimal("300.00"),
                                        "AGENT_CASH",
                                        "ref-2",
                                        null,
                                        null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(wallet.getBalances(walletId).available()).isEqualByComparingTo("0.00");
    }

    @Test
    void confirmedAgentCashCreditsTheWallet() {
        Balances balances =
                service.topUp(
                        walletId, new BigDecimal("300.00"), "AGENT_CASH", "ref-2", null, "T-001");

        assertThat(balances.available()).isEqualByComparingTo("300.00");
    }

    @Test
    void theSameReferenceCreditsOnlyOnce() {
        service.topUp(walletId, new BigDecimal("200.00"), "CARD", "ref-1", "tok_ok", null);
        Balances second =
                service.topUp(walletId, new BigDecimal("200.00"), "CARD", "ref-1", "tok_ok", null);

        assertThat(second.available()).isEqualByComparingTo("200.00");
    }

    @Test
    void theSameReferenceWithADifferentAmountIsAConflict() {
        service.topUp(walletId, new BigDecimal("200.00"), "CARD", "ref-1", "tok_ok", null);

        assertThatThrownBy(
                        () ->
                                service.topUp(
                                        walletId,
                                        new BigDecimal("300.00"),
                                        "CARD",
                                        "ref-1",
                                        "tok_ok",
                                        null))
                .isInstanceOf(TopUpConflictException.class);
        assertThat(wallet.getBalances(walletId).available()).isEqualByComparingTo("200.00");
    }

    @Test
    void unknownMethodIsRejected() {
        assertThatThrownBy(
                        () ->
                                service.topUp(
                                        walletId, new BigDecimal("10.00"), "BITCOIN", "r", null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unknownWalletIsReported() {
        assertThatThrownBy(
                        () ->
                                service.topUp(
                                        UUID.randomUUID(),
                                        new BigDecimal("10.00"),
                                        "CARD",
                                        "r",
                                        "tok_ok",
                                        null))
                .isInstanceOf(WalletNotFoundException.class);
    }
}
