package com.paylink.accounts.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.accounts.api.RefundResult;
import com.paylink.accounts.domain.Direction;
import com.paylink.accounts.domain.EntryType;
import com.paylink.accounts.persistence.LedgerEntryEntity;
import com.paylink.accounts.persistence.LedgerEntryRepository;
import com.paylink.accounts.persistence.WalletEntity;
import com.paylink.accounts.persistence.WalletRepository;
import com.paylink.audit.service.AuditService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

/** FR-27 wallet side (R-REF-01): the full charged amount is credited once. */
@DataJpaTest(
        properties = {
            "spring.flyway.enabled=false",
            "spring.jpa.hibernate.ddl-auto=create-drop"
        })
@Import({WalletService.class, AuditService.class})
class WalletRefundTest {

    @Autowired WalletService service;
    @Autowired WalletRepository wallets;
    @Autowired LedgerEntryRepository ledger;

    UUID walletId;

    @BeforeEach
    void createWallet() {
        walletId = wallets.save(new WalletEntity(UUID.randomUUID(), "CUSTOMER")).getId();
        service.credit(walletId, new BigDecimal("500.00"), "TOP_UP", "seed-" + walletId);
    }

    /** Pays 350.00 plus a 2.50 fee: holds and charges 352.50. */
    private UUID chargedPayment() {
        UUID paymentId = UUID.randomUUID();
        service.hold(walletId, paymentId, new BigDecimal("352.50"));
        service.charge(paymentId);
        return paymentId;
    }

    @Test
    void refundCreditsTheFullChargedAmount() {
        UUID paymentId = chargedPayment();
        assertThat(service.getBalances(walletId).available()).isEqualByComparingTo("147.50");

        RefundResult result = service.refundCompletedPayment(paymentId, UUID.randomUUID());

        assertThat(result).isEqualTo(RefundResult.REFUNDED);
        assertThat(service.getBalances(walletId).available()).isEqualByComparingTo("500.00");
        assertThat(service.getBalances(walletId).held()).isEqualByComparingTo("0.00");
    }

    @Test
    void refundWritesOneLedgerLineLinkedToThePayment() {
        UUID paymentId = chargedPayment();
        UUID refundId = UUID.randomUUID();

        service.refundCompletedPayment(paymentId, refundId);

        List<LedgerEntryEntity> refunds =
                ledger.findByPaymentIdOrderByCreatedAtAsc(paymentId).stream()
                        .filter(entry -> entry.getEntryType() == EntryType.REFUND)
                        .toList();
        assertThat(refunds).hasSize(1);
        assertThat(refunds.get(0).getDirection()).isEqualTo(Direction.CREDIT);
        assertThat(refunds.get(0).getAmount()).isEqualByComparingTo("352.50");
        assertThat(refunds.get(0).getCorrelationId()).isEqualTo(refundId.toString());
    }

    @Test
    void approvingTheSameRefundTwiceCreditsOnce() {
        UUID paymentId = chargedPayment();
        UUID refundId = UUID.randomUUID();

        RefundResult first = service.refundCompletedPayment(paymentId, refundId);
        RefundResult second = service.refundCompletedPayment(paymentId, refundId);

        assertThat(first).isEqualTo(RefundResult.REFUNDED);
        assertThat(second).isEqualTo(RefundResult.ALREADY_REFUNDED);
        assertThat(service.getBalances(walletId).available()).isEqualByComparingTo("500.00");
    }

    @Test
    void aSecondRefundForTheSamePaymentIsRefused() {
        UUID paymentId = chargedPayment();
        service.refundCompletedPayment(paymentId, UUID.randomUUID());

        assertThatThrownBy(() -> service.refundCompletedPayment(paymentId, UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already been refunded");
        assertThat(service.getBalances(walletId).available()).isEqualByComparingTo("500.00");
    }

    @Test
    void aPaymentThatWasNotChargedCannotBeRefunded() {
        UUID heldOnly = UUID.randomUUID();
        service.hold(walletId, heldOnly, new BigDecimal("100.00"));
        UUID released = UUID.randomUUID();
        service.hold(walletId, released, new BigDecimal("50.00"));
        service.release(released);

        assertThatThrownBy(() -> service.refundCompletedPayment(heldOnly, UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> service.refundCompletedPayment(released, UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class);
        assertThat(service.getBalances(walletId).available()).isEqualByComparingTo("400.00");
    }

    @Test
    void anUnknownPaymentCannotBeRefunded() {
        assertThatThrownBy(() -> service.refundCompletedPayment(UUID.randomUUID(), UUID.randomUUID()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aRefundNeedsARefundId() {
        UUID paymentId = chargedPayment();

        assertThatThrownBy(() -> service.refundCompletedPayment(paymentId, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
