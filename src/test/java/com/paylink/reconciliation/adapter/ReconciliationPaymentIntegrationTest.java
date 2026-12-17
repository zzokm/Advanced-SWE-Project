package com.paylink.reconciliation.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;

import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.service.CustomerService;
import com.paylink.accounts.service.RegisteredCustomer;
import com.paylink.common.events.EventNames;
import com.paylink.common.events.EventPublisher;
import com.paylink.common.events.PaymentCompletedPayload;
import com.paylink.common.events.PaymentFailedPayload;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.persistence.PaymentEntity;
import com.paylink.payment.persistence.PaymentEntityTestFactory;
import com.paylink.payment.persistence.PaymentJpaRepository;
import com.paylink.reconciliation.domain.ReconciliationOutcome;
import com.paylink.reconciliation.domain.SettlementSource;
import com.paylink.reconciliation.persistence.ReconciliationItemEntity;
import com.paylink.reconciliation.persistence.ReconciliationItemRepository;
import com.paylink.reconciliation.persistence.ReconciliationReportEntity;
import com.paylink.reconciliation.service.ReconciliationService;
import com.paylink.reconciliation.service.SettlementImportResult;
import com.paylink.reconciliation.service.SettlementImportService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Verifies real payment lookup and resolution adapters together with ReconciliationService (FR-26,
 * hard case #7).
 */
@SpringBootTest
class ReconciliationPaymentIntegrationTest {

    @Autowired JdbcTemplate jdbc;
    @Autowired CustomerService customers;
    @Autowired WalletOperations wallet;
    @Autowired PaymentJpaRepository payments;
    @Autowired SettlementImportService importer;
    @Autowired ReconciliationService reconciliation;
    @Autowired ReconciliationItemRepository items;

    @MockBean EventPublisher events;

    @Test
    @DisplayName("Reconciliation matches real DB payments, flags failed-but-listed, and resolves UNKNOWN")
    void reconcilesRealPersistedPayments() {
        jdbc.execute(
                "CREATE TABLE IF NOT EXISTS billers (id UUID PRIMARY KEY, code VARCHAR(50) UNIQUE NOT NULL,"
                        + " name VARCHAR(255) NOT NULL, protocol VARCHAR(50) NOT NULL, is_active BOOLEAN NOT NULL)");
        jdbc.execute(
                "CREATE TABLE IF NOT EXISTS services (id UUID PRIMARY KEY, biller_id UUID NOT NULL,"
                        + " name VARCHAR(255) NOT NULL, service_type VARCHAR(50) NOT NULL,"
                        + " min_amount DECIMAL(18,2) NOT NULL, max_amount DECIMAL(18,2) NOT NULL,"
                        + " is_active BOOLEAN NOT NULL)");

        UUID billerId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        String billerCode = "REC_" + billerId.toString().substring(0, 6);
        jdbc.update(
                "INSERT INTO billers (id, code, name, protocol, is_active) VALUES (?, ?, ?, ?, TRUE)",
                billerId,
                billerCode,
                "Recon Co",
                "REST_JSON");
        jdbc.update(
                "INSERT INTO services (id, biller_id, name, service_type, min_amount, max_amount, is_active)"
                        + " VALUES (?, ?, ?, ?, 5.00, 10000.00, TRUE)",
                serviceId,
                billerId,
                "Electricity",
                "ELECTRICITY");

        RegisteredCustomer customer =
                customers.register(
                        "Recon Customer",
                        "012" + String.format("%08d", Math.abs(System.nanoTime() % 100_000_000L)),
                        null);
        wallet.credit(
                customer.walletId(),
                new BigDecimal("1000.00"),
                "TOP_UP",
                "recon-seed-" + UUID.randomUUID());

        OffsetDateTime dayTime = OffsetDateTime.parse("2026-10-18T12:00:00+02:00");
        LocalDate day = LocalDate.parse("2026-10-18");

        // 1. UNKNOWN listed in file -> becomes COMPLETED with RECONCILIATION resolution
        UUID unkListedId = UUID.randomUUID();
        String unkListedRef = "PAY-UNK-OK-" + UUID.randomUUID();
        savePayment(unkListedId, unkListedRef, customer, billerId, serviceId, "100.00", "2.50", PaymentStatus.UNKNOWN, dayTime);
        wallet.hold(customer.walletId(), unkListedId, new BigDecimal("102.50"));

        // 2. UNKNOWN missing from file -> becomes FAILED then REFUNDED
        UUID unkMissingId = UUID.randomUUID();
        String unkMissingRef = "PAY-UNK-MISS-" + UUID.randomUUID();
        savePayment(unkMissingId, unkMissingRef, customer, billerId, serviceId, "50.00", "2.50", PaymentStatus.UNKNOWN, dayTime);
        wallet.hold(customer.walletId(), unkMissingId, new BigDecimal("52.50"));

        // 3. REFUNDED (failed) listed in file -> flagged FAILED_BUT_LISTED and unchanged
        UUID failedListedId = UUID.randomUUID();
        String failedListedRef = "PAY-FAIL-LIST-" + UUID.randomUUID();
        savePayment(failedListedId, failedListedRef, customer, billerId, serviceId, "75.00", "2.50", PaymentStatus.REFUNDED, dayTime);

        String csv =
                "payment_reference,biller_reference,amount,paid_at\n"
                        + unkListedRef
                        + ",BILL-OK-1,100.00,2026-10-18T12:00:05+02:00\n"
                        + failedListedRef
                        + ",BILL-FAIL-1,75.00,2026-10-18T12:01:00+02:00\n";

        SettlementImportResult imported =
                importer.importFile(billerCode, day, csv, SettlementSource.MANUAL_IMPORT);
        ReconciliationReportEntity report = reconciliation.reconcile(imported.settlementId());

        List<ReconciliationItemEntity> findings =
                items.findByReportIdOrderByCreatedAt(report.getId());
        assertThat(findings)
                .extracting(ReconciliationItemEntity::getOutcome)
                .containsExactlyInAnyOrder(
                        ReconciliationOutcome.UNKNOWN_RESOLVED_COMPLETED,
                        ReconciliationOutcome.FAILED_BUT_LISTED,
                        ReconciliationOutcome.UNKNOWN_RESOLVED_FAILED);

        assertThat(payments.findById(unkListedId).orElseThrow().getState())
                .isEqualTo(PaymentStatus.COMPLETED);
        assertThat(payments.findById(unkMissingId).orElseThrow().getState())
                .isEqualTo(PaymentStatus.REFUNDED);
        assertThat(payments.findById(failedListedId).orElseThrow().getState())
                .isEqualTo(PaymentStatus.REFUNDED);

        Balances balances = wallet.getBalances(customer.walletId());
        // 1000.00 - 102.50 (captured) = 897.50 available; 52.50 released -> 0.00 held
        assertThat(balances.available()).isEqualByComparingTo("897.50");
        assertThat(balances.held()).isEqualByComparingTo("0.00");

        verify(events)
                .publish(
                        argThat(
                                env ->
                                        EventNames.PAYMENT_COMPLETED.equals(env.eventName())
                                                && env.payload() instanceof PaymentCompletedPayload p
                                                && unkListedId.equals(p.paymentId())
                                                && "RECONCILIATION".equals(p.resolvedBy())));
        verify(events)
                .publish(
                        argThat(
                                env ->
                                        EventNames.PAYMENT_FAILED.equals(env.eventName())
                                                && env.payload() instanceof PaymentFailedPayload p
                                                && unkMissingId.equals(p.paymentId())
                                                && "BILLER_REFUSED".equals(p.failureCode())
                                                && "RECONCILIATION".equals(p.resolvedBy())));
    }

    private void savePayment(
            UUID id,
            String ref,
            RegisteredCustomer customer,
            UUID billerId,
            UUID serviceId,
            String bill,
            String fee,
            PaymentStatus state,
            OffsetDateTime at) {
        BigDecimal billAmount = new BigDecimal(bill);
        BigDecimal feeAmount = new BigDecimal(fee);
        PaymentEntity entity = PaymentEntityTestFactory.create();
        entity.setId(id);
        entity.setReference(ref);
        entity.setIdempotencyKey("idem-" + id);
        entity.setCustomerId(customer.customerId());
        entity.setWalletId(customer.walletId());
        entity.setBillerId(billerId);
        entity.setServiceId(serviceId);
        entity.setBillAmount(billAmount);
        entity.setFeeAmount(feeAmount);
        entity.setTotalAmount(billAmount.add(feeAmount));
        entity.setState(state);
        entity.setCreatedAt(at);
        entity.setUpdatedAt(at);
        payments.save(entity);
    }
}
