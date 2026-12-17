package com.paylink.payment.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.domain.EntryType;
import com.paylink.accounts.persistence.LedgerEntryRepository;
import com.paylink.accounts.service.CustomerService;
import com.paylink.accounts.service.RegisteredCustomer;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Hard case #1: the app sends the same payment twice; only one payment and one charge exist. */
@SpringBootTest
@AutoConfigureMockMvc
class PaymentApiHardCase1Test {

    @Autowired MockMvc mvc;

    @org.springframework.boot.test.mock.mockito.MockBean
    com.paylink.payment.port.FeeCalculationPort fees;

    @org.junit.jupiter.api.BeforeEach
    void noFee() {
        org.mockito.Mockito.when(
                        fees.calculateFee(
                                org.mockito.ArgumentMatchers.any(),
                                org.mockito.ArgumentMatchers.any(),
                                org.mockito.ArgumentMatchers.any()))
                .thenReturn(new java.math.BigDecimal("0.00"));
    }

    @Autowired ObjectMapper json;
    @Autowired CustomerService customers;
    @Autowired WalletOperations wallet;
    @Autowired LedgerEntryRepository ledger;

    @Test
    void sameRequestTwiceReturnsTheFirstResultAndChargesOnce() throws Exception {
        RegisteredCustomer customer = customers.register("Hard Case One", uniquePhone(), null);
        wallet.credit(
                customer.walletId(),
                new BigDecimal("500.00"),
                "TOP_UP",
                "seed-" + UUID.randomUUID());
        String key = "hc1-" + UUID.randomUUID();
        String body = body(customer, "100.00");

        MvcResult first = postPayment(key, body);
        MvcResult second = postPayment(key, body);

        JsonNode firstBody = json.readTree(first.getResponse().getContentAsString());
        JsonNode secondBody = json.readTree(second.getResponse().getContentAsString());
        UUID paymentId = UUID.fromString(firstBody.get("paymentId").asText());

        assertThat(secondBody.get("paymentId").asText()).isEqualTo(paymentId.toString());
        assertThat(firstBody.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(secondBody.get("status").asText()).isEqualTo("COMPLETED");

        Balances balances = wallet.getBalances(customer.walletId());
        assertThat(balances.available()).isEqualByComparingTo("400.00");
        assertThat(balances.held()).isEqualByComparingTo("0.00");

        long charges =
                ledger.findAll().stream()
                        .filter(entry -> paymentId.equals(entry.getPaymentId()))
                        .filter(entry -> entry.getEntryType() == EntryType.HOLD_CAPTURED)
                        .count();
        assertThat(charges).isEqualTo(1);
    }

    @Test
    void sixthPaymentInOneMinuteIsRejectedByTheVelocityRule() throws Exception {
        RegisteredCustomer customer = customers.register("Velocity Case", uniquePhone(), null);
        wallet.credit(
                customer.walletId(),
                new BigDecimal("1000.00"),
                "TOP_UP",
                "seed-" + UUID.randomUUID());

        for (int i = 1; i <= 5; i++) {
            MvcResult result =
                    postPayment("vel-" + UUID.randomUUID(), body(customer, "100.00"));
            assertThat(
                            json.readTree(result.getResponse().getContentAsString())
                                    .get("status")
                                    .asText())
                    .isEqualTo("COMPLETED");
        }

        MvcResult sixth = postPayment("vel-" + UUID.randomUUID(), body(customer, "10.00"));
        JsonNode sixthBody = json.readTree(sixth.getResponse().getContentAsString());

        assertThat(sixthBody.get("status").asText()).isEqualTo("REJECTED");
        assertThat(sixthBody.get("message").asText()).contains("Too many payments");

        Balances balances = wallet.getBalances(customer.walletId());
        assertThat(balances.available()).isEqualByComparingTo("500.00");
        assertThat(balances.held()).isEqualByComparingTo("0.00");
    }

    private MvcResult postPayment(String key, String body) throws Exception {        return mvc.perform(
                        post("/api/v1/payments")
                                .header("Idempotency-Key", key)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private String body(RegisteredCustomer customer, String amount) throws Exception {
        return json.writeValueAsString(
                Map.of(
                        "customerId", customer.customerId().toString(),
                        "walletId", customer.walletId().toString(),
                        "billerId", UUID.randomUUID().toString(),
                        "serviceId", UUID.randomUUID().toString(),
                        "billAmount", amount));
    }

    private String uniquePhone() {
        return String.format("010%08d", Math.abs(System.nanoTime() % 100_000_000L));
    }
}
