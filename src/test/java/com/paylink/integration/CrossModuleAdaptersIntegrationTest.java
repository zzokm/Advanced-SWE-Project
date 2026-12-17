package com.paylink.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.accounts.domain.Bucket;
import com.paylink.accounts.domain.Direction;
import com.paylink.accounts.domain.EntryType;
import com.paylink.accounts.persistence.CustomerEntity;
import com.paylink.accounts.persistence.CustomerRepository;
import com.paylink.accounts.persistence.LedgerEntryEntity;
import com.paylink.accounts.persistence.LedgerEntryRepository;
import com.paylink.fraud.VelocityFraudCheck;
import com.paylink.notifications.port.BillerNameLookupPort;
import com.paylink.notifications.port.Contact;
import com.paylink.notifications.port.RecipientContactPort;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.FraudCheckPort.FraudDecision;
import com.paylink.payment.port.FraudContext;
import com.paylink.payment.port.PaymentRepositoryPort;
import com.paylink.reconciliation.persistence.ReconciliationReportEntity;
import com.paylink.reconciliation.port.PaymentLookupPort;
import com.paylink.reconciliation.port.PaymentOutcome;
import com.paylink.reconciliation.port.PaymentSnapshot;
import com.paylink.reconciliation.service.ReconciliationService;
import com.paylink.support.port.AccountBlockPort;
import com.paylink.support.port.DailyTotals;
import com.paylink.support.port.DailyTotalsPort;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

/** Cross-module integration tests for the real adapters replacing the Phase 2 placeholders (A-INT-01). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CrossModuleAdaptersIntegrationTest {

    private static final UUID ELECTROCO_BILLER_ID =
            UUID.fromString("3f4f3af2-63b5-4ad4-9bb0-000000000001");
    private static final UUID ELECTROCO_SERVICE_ID =
            UUID.fromString("3f4f3af2-63b5-4ad4-9bb0-000000000002");
    private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired CustomerRepository customers;
    @Autowired PaymentRepositoryPort payments;
    @Autowired LedgerEntryRepository ledgerEntries;
    @Autowired BillerNameLookupPort billerNames;
    @Autowired RecipientContactPort recipientContacts;
    @Autowired PaymentLookupPort paymentLookup;
    @Autowired ReconciliationService reconciliationService;
    @Autowired AccountBlockPort accountBlocks;
    @Autowired VelocityFraudCheck velocityFraudCheck;
    @Autowired DailyTotalsPort dailyTotals;
    @Autowired Clock clock;

    @BeforeEach
    void ensureBillerCatalogRow() {
        jdbc.execute(
                "CREATE TABLE IF NOT EXISTS billers ("
                        + "id UUID PRIMARY KEY, code VARCHAR(64) NOT NULL UNIQUE, "
                        + "name VARCHAR(255) NOT NULL, protocol VARCHAR(32) NOT NULL, "
                        + "is_active BOOLEAN NOT NULL DEFAULT TRUE)");
        jdbc.update(
                "MERGE INTO billers (id, code, name, protocol, is_active) KEY (id) VALUES (?, ?, ?, ?, ?)",
                ELECTROCO_BILLER_ID,
                "ELECTROCO",
                "ElectroCo",
                "REST_JSON",
                true);
        jdbc.execute(
                "CREATE TABLE IF NOT EXISTS services ("
                        + "id UUID PRIMARY KEY, biller_id UUID NOT NULL, name VARCHAR(255) NOT NULL, "
                        + "service_type VARCHAR(50) NOT NULL, min_amount DECIMAL(18, 2) NOT NULL, "
                        + "max_amount DECIMAL(18, 2) NOT NULL, is_active BOOLEAN NOT NULL)");
        jdbc.update(
                "MERGE INTO services (id, biller_id, name, service_type, min_amount, max_amount, is_active) "
                        + "KEY (id) VALUES (?, ?, ?, ?, ?, ?, ?)",
                ELECTROCO_SERVICE_ID,
                ELECTROCO_BILLER_ID,
                "Electricity",
                "ELECTRICITY",
                new BigDecimal("5.00"),
                new BigDecimal("10000.00"),
                true);
    }

    @Test
    @DisplayName("Notifications adapters resolve biller display name and customer contact from DB")
    void notificationsAdaptersResolveRealData() {
        CustomerEntity customer =
                customers.save(new CustomerEntity("Sara", "+201001112233", "sara@example.com"));

        assertThat(billerNames.nameOf(ELECTROCO_BILLER_ID)).isEqualTo("ElectroCo");
        Contact contact = recipientContacts.contactFor(customer.getId());
        assertThat(contact.phone()).isEqualTo("+201001112233");
        assertThat(contact.email()).isEqualTo("sara@example.com");
    }

    @Test
    @DisplayName("Reconciliation lookup finds persisted payments and detects hard-case #7 discrepancy")
    void reconciliationLookupAndDiscrepancy() throws Exception {
        OffsetDateTime now = OffsetDateTime.now(clock);
        LocalDate todayCairo = now.atZoneSameInstant(CAIRO).toLocalDate();

        String ref = "PAY-REC-" + UUID.randomUUID().toString().substring(0, 8);
        Payment failed =
                newPayment(
                        ref,
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        PaymentStatus.FAILED,
                        "150.00",
                        "2.50",
                        now);
        payments.save(failed);

        PaymentSnapshot snapshot = paymentLookup.findByReference(ref).orElseThrow();
        assertThat(snapshot.outcome()).isEqualTo(PaymentOutcome.FAILED);
        assertThat(snapshot.billAmount()).isEqualByComparingTo("150.00");

        List<PaymentSnapshot> dayPayments = paymentLookup.findByBillerAndDay("ELECTROCO", todayCairo);
        assertThat(dayPayments).extracting(PaymentSnapshot::paymentReference).contains(ref);

        String csv =
                "payment_reference,biller_reference,amount,paid_at\n"
                        + ref
                        + ",EL-999,150.00,"
                        + todayCairo
                        + "T10:00:00Z\n";

        MvcResult importResult =
                mvc.perform(
                                multipart("/api/v1/reconciliation/settlements/ELECTROCO/" + todayCairo)
                                        .file(
                                                new MockMultipartFile(
                                                        "file",
                                                        "settlement.csv",
                                                        "text/csv",
                                                        csv.getBytes(StandardCharsets.UTF_8)))
                                        .header("X-Actor-Id", "admin-1")
                                        .header("X-Actor-Role", "ADMIN"))
                        .andExpect(status().isAccepted())
                        .andExpect(jsonPath("$.status").value("RECEIVED"))
                        .andReturn();

        UUID settlementId =
                UUID.fromString(
                        objectMapper
                                .readTree(importResult.getResponse().getContentAsString())
                                .get("settlementId")
                                .asText());
        ReconciliationReportEntity report = reconciliationService.reconcile(settlementId);

        mvc.perform(
                        get("/api/v1/reconciliation/reports/" + report.getId())
                                .header("X-Actor-Id", "admin-1")
                                .header("X-Actor-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.differenceCount").value(1))
                .andExpect(jsonPath("$.items[0].outcome").value("FAILED_BUT_LISTED"))
                .andExpect(jsonPath("$.items[0].paymentReference").value(ref));
    }

    @Test
    @DisplayName("Support block persists to fraud_account_blocks and is enforced by VelocityFraudCheck")
    void supportBlockEnforcedByFraud() throws Exception {
        UUID customerId =
                customers
                        .save(
                                new CustomerEntity(
                                        "Support integration",
                                        UUID.randomUUID().toString(),
                                        null))
                        .getId();
        UUID walletId = UUID.randomUUID();

        mvc.perform(
                        post("/api/v1/support/customers/" + customerId + "/block")
                                .header("X-Actor-Id", "support-1")
                                .header("X-Actor-Role", "SUPPORT")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"reason\":\"Suspicious activity\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));

        assertThat(accountBlocks.isBlocked(customerId)).isTrue();
        FraudDecision blockedDecision =
                velocityFraudCheck.evaluate(
                        new FraudContext(
                                customerId,
                                walletId,
                                UUID.randomUUID(),
                                new BigDecimal("100.00"),
                                new BigDecimal("102.50")));
        assertThat(blockedDecision.allowed()).isFalse();

        mvc.perform(
                        post("/api/v1/support/customers/" + customerId + "/unblock")
                                .header("X-Actor-Id", "support-1")
                                .header("X-Actor-Role", "SUPPORT")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"reason\":\"Verified customer\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertThat(accountBlocks.isBlocked(customerId)).isFalse();
        FraudDecision allowedDecision =
                velocityFraudCheck.evaluate(
                        new FraudContext(
                                customerId,
                                walletId,
                                UUID.randomUUID(),
                                new BigDecimal("100.00"),
                                new BigDecimal("102.50")));
        assertThat(allowedDecision.allowed()).isTrue();
    }

    @Test
    @DisplayName("Support payment search returns persisted payment and ledger history; daily totals aggregate real rows")
    void supportSearchAndDailyTotals() throws Exception {
        OffsetDateTime now = OffsetDateTime.now(clock);
        LocalDate todayCairo = now.atZoneSameInstant(CAIRO).toLocalDate();
        DailyTotals baseline = dailyTotals.totalsFor(todayCairo);

        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        String ref = "PAY-SUP-" + UUID.randomUUID().toString().substring(0, 8);
        Payment completed =
                newPayment(
                        ref,
                        customerId,
                        walletId,
                        PaymentStatus.COMPLETED,
                        "200.00",
                        "2.50",
                        now);
        payments.save(completed);

        ledgerEntries.save(
                new LedgerEntryEntity(
                        walletId,
                        completed.getId(),
                        null,
                        EntryType.HOLD_CAPTURED,
                        Direction.DEBIT,
                        Bucket.HELD,
                        new BigDecimal("202.50"),
                        "Bill payment captured",
                        "SYSTEM",
                        "payment-service",
                        completed.getId().toString()));

        ledgerEntries.save(
                new LedgerEntryEntity(
                        UUID.randomUUID(),
                        completed.getId(),
                        null,
                        EntryType.COMMISSION_CREDIT,
                        Direction.CREDIT,
                        Bucket.AVAILABLE,
                        new BigDecimal("1.00"),
                        "Agent commission 40%",
                        "SYSTEM",
                        "commission-service",
                        completed.getId().toString()));

        mvc.perform(
                        get("/api/v1/support/payments/" + ref)
                                .header("X-Actor-Id", "support-1")
                                .header("X-Actor-Role", "SUPPORT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment.reference").value(ref))
                .andExpect(jsonPath("$.payment.state").value("COMPLETED"))
                .andExpect(jsonPath("$.ledger[0].type").value("HOLD_CAPTURED"))
                .andExpect(jsonPath("$.ledger[0].amount").value("202.50"));

        mvc.perform(
                        get("/api/v1/admin/reports/daily-totals")
                                .param("date", todayCairo.toString())
                                .header("X-Actor-Id", "admin-1")
                                .header("X-Actor-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedCount").value(baseline.completedCount() + 1))
                .andExpect(
                        jsonPath("$.completedAmount")
                                .value(addMoney(baseline.completedAmount(), "202.50")))
                .andExpect(
                        jsonPath("$.feesEarned").value(addMoney(baseline.feesEarned(), "2.50")))
                .andExpect(
                        jsonPath("$.commissionsPaid")
                                .value(addMoney(baseline.commissionsPaid(), "1.00")));
    }

    private static String addMoney(String base, String delta) {
        return new BigDecimal(base).add(new BigDecimal(delta)).toPlainString();
    }

    private static Payment newPayment(
            String reference,
            UUID customerId,
            UUID walletId,
            PaymentStatus state,
            String billAmount,
            String feeAmount,
            OffsetDateTime now) {
        BigDecimal bill = new BigDecimal(billAmount);
        BigDecimal fee = new BigDecimal(feeAmount);
        return new Payment(
                UUID.randomUUID(),
                reference,
                "idem-" + reference,
                customerId,
                walletId,
                ELECTROCO_BILLER_ID,
                ELECTROCO_SERVICE_ID,
                null,
                bill,
                fee,
                bill.add(fee),
                state,
                now);
    }
}
