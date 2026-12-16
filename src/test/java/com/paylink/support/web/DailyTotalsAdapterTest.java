package com.paylink.support.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.accounts.domain.Bucket;
import com.paylink.accounts.domain.Direction;
import com.paylink.accounts.domain.EntryType;
import com.paylink.accounts.persistence.CustomerEntity;
import com.paylink.accounts.persistence.CustomerRepository;
import com.paylink.accounts.persistence.LedgerEntryEntity;
import com.paylink.accounts.persistence.LedgerEntryRepository;
import com.paylink.accounts.persistence.WalletEntity;
import com.paylink.accounts.persistence.WalletRepository;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.persistence.PaymentEntity;
import com.paylink.payment.persistence.PaymentEntityTestFactory;
import com.paylink.payment.persistence.PaymentJpaRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** FR-28: DailyTotalsAdapter reads completed totals, ledger fees/commissions, and biller failures. */
@SpringBootTest
@AutoConfigureMockMvc
class DailyTotalsAdapterTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired CustomerRepository customers;
    @Autowired WalletRepository wallets;
    @Autowired PaymentJpaRepository payments;
    @Autowired LedgerEntryRepository ledger;

    @Test
    @DisplayName("Daily totals match completed payments, ledger fees, commissions, and refunded failures")
    void computesCairoDayTotalsFromPaymentsAndLedger() throws Exception {
        jdbc.execute(
                "CREATE TABLE IF NOT EXISTS billers (id UUID PRIMARY KEY, code VARCHAR(50) UNIQUE NOT NULL,"
                        + " name VARCHAR(255) NOT NULL, protocol VARCHAR(50) NOT NULL, is_active BOOLEAN NOT NULL)");
        UUID electroId = UUID.randomUUID();
        UUID aquaId = UUID.randomUUID();
        String electroCode = "EL_" + electroId.toString().substring(0, 6);
        String aquaCode = "AQ_" + aquaId.toString().substring(0, 6);
        jdbc.update(
                "INSERT INTO billers (id, code, name, protocol, is_active) VALUES (?, ?, ?, ?, TRUE)",
                electroId,
                electroCode,
                "ElectroCo",
                "REST_JSON");
        jdbc.update(
                "INSERT INTO billers (id, code, name, protocol, is_active) VALUES (?, ?, ?, ?, TRUE)",
                aquaId,
                aquaCode,
                "AquaCo",
                "SOAP_XML");

        UUID customerId =
                customers
                        .save(new CustomerEntity("Totals Test", "010" + Math.abs(System.nanoTime() % 100_000_000L), null))
                        .getId();
        UUID walletId = wallets.save(new WalletEntity(customerId, "CUSTOMER")).getId();
        UUID serviceId = UUID.randomUUID();

        // Day under test: 2026-10-15 Africa/Cairo (+02:00)
        OffsetDateTime cairoMorning = OffsetDateTime.parse("2026-10-15T10:00:00+02:00");
        OffsetDateTime cairoLate = OffsetDateTime.parse("2026-10-15T22:00:00+02:00");

        PaymentEntity completed = PaymentEntityTestFactory.create();
        completed.setId(UUID.randomUUID());
        completed.setReference("PAY-TOT-1-" + UUID.randomUUID());
        completed.setIdempotencyKey("idem-tot-1-" + UUID.randomUUID());
        completed.setCustomerId(customerId);
        completed.setWalletId(walletId);
        completed.setBillerId(electroId);
        completed.setServiceId(serviceId);
        completed.setBillAmount(new BigDecimal("100.00"));
        completed.setFeeAmount(new BigDecimal("2.50"));
        completed.setTotalAmount(new BigDecimal("102.50"));
        completed.setState(PaymentStatus.COMPLETED);
        completed.setCreatedAt(cairoMorning);
        completed.setUpdatedAt(cairoMorning);
        payments.save(completed);

        LedgerEntryEntity captured =
                new LedgerEntryEntity(
                        walletId,
                        completed.getId(),
                        null,
                        EntryType.HOLD_CAPTURED,
                        Direction.DEBIT,
                        Bucket.HELD,
                        new BigDecimal("102.50"),
                        "Payment charged",
                        "SYSTEM",
                        "wallet-service",
                        completed.getReference());
        payments.flush();
        ledger.save(captured);
        jdbc.update(
                "UPDATE ledger_entries SET created_at = ? WHERE id = ?",
                java.sql.Timestamp.from(cairoMorning.toInstant()),
                captured.getId());

        LedgerEntryEntity commission =
                new LedgerEntryEntity(
                        walletId,
                        completed.getId(),
                        null,
                        EntryType.COMMISSION_CREDIT,
                        Direction.CREDIT,
                        Bucket.AVAILABLE,
                        new BigDecimal("1.00"),
                        "Agent commission",
                        "SYSTEM",
                        "wallet-service",
                        "comm-" + completed.getId());
        ledger.save(commission);
        jdbc.update(
                "UPDATE ledger_entries SET created_at = ? WHERE id = ?",
                java.sql.Timestamp.from(cairoMorning.toInstant()),
                commission.getId());

        // A failed payment in PayLink ends in REFUNDED after hold release.
        PaymentEntity failedRefunded = PaymentEntityTestFactory.create();
        failedRefunded.setId(UUID.randomUUID());
        failedRefunded.setReference("PAY-TOT-2-" + UUID.randomUUID());
        failedRefunded.setIdempotencyKey("idem-tot-2-" + UUID.randomUUID());
        failedRefunded.setCustomerId(customerId);
        failedRefunded.setWalletId(walletId);
        failedRefunded.setBillerId(aquaId);
        failedRefunded.setServiceId(serviceId);
        failedRefunded.setBillAmount(new BigDecimal("200.00"));
        failedRefunded.setFeeAmount(new BigDecimal("2.50"));
        failedRefunded.setTotalAmount(new BigDecimal("202.50"));
        failedRefunded.setState(PaymentStatus.REFUNDED);
        failedRefunded.setCreatedAt(cairoLate);
        failedRefunded.setUpdatedAt(cairoLate);
        payments.save(failedRefunded);

        mvc.perform(
                        get("/api/v1/admin/reports/daily-totals")
                                .param("date", "2026-10-15")
                                .header("X-Actor-Id", "admin-1")
                                .header("X-Actor-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-10-15"))
                .andExpect(jsonPath("$.completedCount").value(1))
                .andExpect(jsonPath("$.completedAmount").value("102.50"))
                .andExpect(jsonPath("$.feesEarned").value("2.50"))
                .andExpect(jsonPath("$.commissionsPaid").value("1.00"))
                .andExpect(jsonPath("$.failuresPerBiller[0].billerCode").value(aquaCode))
                .andExpect(jsonPath("$.failuresPerBiller[0].failedCount").value(1));
    }
}
