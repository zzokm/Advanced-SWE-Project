package com.paylink.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.domain.EntryType;
import com.paylink.accounts.persistence.LedgerEntryRepository;
import com.paylink.notifications.inbox.WorkspaceSessions;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RefundWorkflowIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired WorkspaceSessions sessions;
    @Autowired WalletOperations wallet;
    @Autowired PaymentRepositoryPort payments;
    @Autowired LedgerEntryRepository ledger;

    private record Fixture(UUID customer, UUID wallet, UUID payment, String token) {}

    private Fixture completedPayment() throws Exception {
        String phone = String.format("010%08d", ThreadLocalRandom.current().nextInt(100_000_000));
        String body = mvc.perform(post("/api/v1/customers").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Refund Test\",\"phone\":\"" + phone + "\",\"email\":\"" + phone + "@example.com\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        var data = json.readTree(body);
        UUID customer = UUID.fromString(data.get("customerId").asText());
        UUID walletId = UUID.fromString(data.get("walletId").asText());
        UUID biller = UUID.randomUUID();
        UUID service = UUID.randomUUID();
        UUID payment = UUID.randomUUID();
        wallet.credit(walletId, new BigDecimal("500.00"), "TOP_UP", "test-" + payment);
        wallet.hold(walletId, payment, new BigDecimal("352.50"));
        wallet.charge(payment);
        payments.save(new Payment(payment, "PAY-" + payment, "test-" + payment, customer, walletId,
                biller, service, null, new BigDecimal("350.00"), new BigDecimal("2.50"),
                new BigDecimal("352.50"), PaymentStatus.COMPLETED, OffsetDateTime.now()));
        return new Fixture(customer, walletId, payment, sessions.issue(customer));
    }

    private String request(Fixture f) throws Exception {
        String body = mvc.perform(post("/api/v1/workspace/refunds/{id}", f.payment())
                .header("Authorization", "Bearer " + f.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Duplicate bill\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REQUESTED"))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asText();
    }

    @Test
    void approvalIsAuthorizedScopedAndCreditsOnce() throws Exception {
        Fixture f = completedPayment();
        String other = sessions.issue(UUID.randomUUID());
        mvc.perform(post("/api/v1/workspace/refunds/{id}", f.payment()).header("Authorization", "Bearer " + other)
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"No access\"}"))
                .andExpect(status().isNotFound());
        String id = request(f);
        assertThat(request(f)).isEqualTo(id);
        mvc.perform(get("/api/v1/workspace/refunds/{id}", f.payment()).header("Authorization", "Bearer " + other))
                .andExpect(jsonPath("$.refund").doesNotExist());
        mvc.perform(post("/api/v1/support/refunds/{id}/approve", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Verified\"}")).andExpect(status().isUnauthorized());
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/v1/support/refunds/{id}/approve", id)
                    .header("X-Actor-Id", "support-test").header("X-Actor-Role", "SUPPORT")
                    .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Verified\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        }
        assertThat(wallet.getBalances(f.wallet()).available()).isEqualByComparingTo("500.00");
        assertThat(ledger.findByPaymentIdOrderByCreatedAtAsc(f.payment()).stream()
                .filter(e -> e.getEntryType() == EntryType.REFUND).count()).isEqualTo(1);
        assertThat(payments.findById(f.payment()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        mvc.perform(get("/api/v1/workspace/inbox").header("Authorization", "Bearer " + f.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.unread").value(2)).andExpect(jsonPath("$.items[*].eventName", org.hamcrest.Matchers.containsInAnyOrder("wallet.topup", "refund.approved")));
        mvc.perform(post("/api/v1/support/refunds/{id}/reject", id)
                .header("X-Actor-Id", "support-test").header("X-Actor-Role", "SUPPORT")
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Changed mind\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectionDoesNotCreditTheWallet() throws Exception {
        Fixture f = completedPayment();
        String id = request(f);
        mvc.perform(post("/api/v1/support/refunds/{id}/reject", id)
                .header("X-Actor-Id", "support-test").header("X-Actor-Role", "SUPPORT")
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Ineligible\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"));
        assertThat(wallet.getBalances(f.wallet()).available()).isEqualByComparingTo("147.50");
        assertThat(ledger.findByPaymentIdOrderByCreatedAtAsc(f.payment()).stream()
                .filter(e -> e.getEntryType() == EntryType.REFUND).count()).isZero();
    }
}
