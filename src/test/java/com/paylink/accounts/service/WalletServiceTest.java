package com.paylink.accounts.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.HoldResult;
import com.paylink.accounts.persistence.WalletEntity;
import com.paylink.accounts.persistence.WalletRepository;
import com.paylink.audit.persistence.AuditLogEntity;
import com.paylink.audit.persistence.AuditLogRepository;
import com.paylink.audit.service.AuditService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest(
        properties = {
            "spring.flyway.enabled=false",
            "spring.jpa.hibernate.ddl-auto=create-drop"
        })
@Import({WalletService.class, AuditService.class})
class WalletServiceTest {

    @Autowired WalletService service;
    @Autowired WalletRepository wallets;
    @Autowired AuditLogRepository auditLogs;

    UUID walletId;

    @BeforeEach
    void createWallet() {
        walletId = wallets.save(new WalletEntity(UUID.randomUUID(), "CUSTOMER")).getId();
    }

    private BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    @Test
    void newWalletHasZeroBalances() {
        Balances balances = service.getBalances(walletId);

        assertThat(balances.available()).isEqualByComparingTo("0.00");
        assertThat(balances.held()).isEqualByComparingTo("0.00");
    }

    @Test
    void topUpIncreasesAvailableBalance() {
        service.credit(walletId, money("500.00"), "TOP_UP", "topup-1");

        assertThat(service.getBalances(walletId).available()).isEqualByComparingTo("500.00");
    }

    @Test
    void repeatedTopUpWithSameReferenceIsCountedOnce() {
        service.credit(walletId, money("500.00"), "TOP_UP", "topup-1");
        service.credit(walletId, money("500.00"), "TOP_UP", "topup-1");

        assertThat(service.getBalances(walletId).available()).isEqualByComparingTo("500.00");
    }

    @Test
    void holdMovesMoneyFromAvailableToHeld() {
        service.credit(walletId, money("500.00"), "TOP_UP", "topup-1");

        HoldResult result = service.hold(walletId, UUID.randomUUID(), money("352.50"));

        assertThat(result).isEqualTo(HoldResult.HELD);
        Balances balances = service.getBalances(walletId);
        assertThat(balances.available()).isEqualByComparingTo("147.50");
        assertThat(balances.held()).isEqualByComparingTo("352.50");
    }

    @Test
    void holdWithInsufficientFundsChangesNothing() {
        service.credit(walletId, money("100.00"), "TOP_UP", "topup-1");

        HoldResult result = service.hold(walletId, UUID.randomUUID(), money("352.50"));

        assertThat(result).isEqualTo(HoldResult.INSUFFICIENT_FUNDS);
        Balances balances = service.getBalances(walletId);
        assertThat(balances.available()).isEqualByComparingTo("100.00");
        assertThat(balances.held()).isEqualByComparingTo("0.00");
    }

    @Test
    void holdingTheSamePaymentTwiceHoldsOnce() {
        service.credit(walletId, money("500.00"), "TOP_UP", "topup-1");
        UUID paymentId = UUID.randomUUID();

        service.hold(walletId, paymentId, money("352.50"));
        HoldResult second = service.hold(walletId, paymentId, money("352.50"));

        assertThat(second).isEqualTo(HoldResult.HELD);
        assertThat(service.getBalances(walletId).held()).isEqualByComparingTo("352.50");
    }

    @Test
    void releaseReturnsHeldMoneyToAvailable() {
        service.credit(walletId, money("500.00"), "TOP_UP", "topup-1");
        UUID paymentId = UUID.randomUUID();
        service.hold(walletId, paymentId, money("352.50"));

        service.release(paymentId);

        Balances balances = service.getBalances(walletId);
        assertThat(balances.available()).isEqualByComparingTo("500.00");
        assertThat(balances.held()).isEqualByComparingTo("0.00");
    }

    @Test
    void releasingTwiceIsSafe() {
        service.credit(walletId, money("500.00"), "TOP_UP", "topup-1");
        UUID paymentId = UUID.randomUUID();
        service.hold(walletId, paymentId, money("352.50"));

        service.release(paymentId);
        service.release(paymentId);

        assertThat(service.getBalances(walletId).available()).isEqualByComparingTo("500.00");
    }

    @Test
    void chargeMakesTheHeldMoneyAFinalCharge() {
        service.credit(walletId, money("500.00"), "TOP_UP", "topup-1");
        UUID paymentId = UUID.randomUUID();
        service.hold(walletId, paymentId, money("352.50"));

        service.charge(paymentId);

        Balances balances = service.getBalances(walletId);
        assertThat(balances.available()).isEqualByComparingTo("147.50");
        assertThat(balances.held()).isEqualByComparingTo("0.00");
    }

    @Test
    void aChargedPaymentCannotBeReleased() {
        service.credit(walletId, money("500.00"), "TOP_UP", "topup-1");
        UUID paymentId = UUID.randomUUID();
        service.hold(walletId, paymentId, money("352.50"));
        service.charge(paymentId);

        assertThatThrownBy(() -> service.release(paymentId))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void invalidAmountsAreRejected() {
        assertThatThrownBy(() -> service.credit(walletId, money("0.00"), "TOP_UP", "x"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.credit(walletId, money("10.005"), "TOP_UP", "y"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void creditRejectsMissingReference() {
        assertThatThrownBy(() -> service.credit(walletId, money("10.00"), "TOP_UP", " "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void holdRejectsDifferentAmountForSamePayment() {
        service.credit(walletId, money("500.00"), "TOP_UP", "topup-1");
        UUID paymentId = UUID.randomUUID();
        service.hold(walletId, paymentId, money("100.00"));

        assertThatThrownBy(() -> service.hold(walletId, paymentId, money("120.00")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void holdRejectsSamePaymentOnDifferentWallet() {
        service.credit(walletId, money("500.00"), "TOP_UP", "topup-1");
        UUID otherWallet = wallets.save(new WalletEntity(UUID.randomUUID(), "CUSTOMER")).getId();
        service.credit(otherWallet, money("500.00"), "TOP_UP", "topup-2");
        UUID paymentId = UUID.randomUUID();
        service.hold(walletId, paymentId, money("100.00"));

        assertThatThrownBy(() -> service.hold(otherWallet, paymentId, money("100.00")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void moneyMovementsWriteAuditEntriesWithoutDuplicatesOnReplay() {
        service.credit(walletId, money("500.00"), "TOP_UP", "topup-audit-1");
        service.credit(walletId, money("500.00"), "TOP_UP", "topup-audit-1");

        UUID p1 = UUID.randomUUID();
        service.hold(walletId, p1, money("100.00"));
        service.hold(walletId, p1, money("100.00"));
        service.charge(p1);
        service.charge(p1);

        UUID p2 = UUID.randomUUID();
        service.hold(walletId, p2, money("50.00"));
        service.release(p2);
        service.release(p2);

        List<AuditLogEntity> entries = auditLogs.findByEntityId(walletId);
        assertThat(entries)
                .extracting(AuditLogEntity::getAction)
                .containsExactlyInAnyOrder(
                        "WALLET_TOP_UP",
                        "WALLET_HOLD_CREATED",
                        "WALLET_HOLD_CAPTURED",
                        "WALLET_HOLD_CREATED",
                        "WALLET_HOLD_RELEASED");
    }
}
