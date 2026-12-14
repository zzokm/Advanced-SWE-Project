package com.paylink.payment.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.service.CustomerService;
import com.paylink.accounts.service.RegisteredCustomer;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.port.BillerGatewayPort;
import com.paylink.payment.port.BillerGatewayPort.BillerPaymentResult;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Hard case #2: the biller does not answer, so the payment is UNKNOWN and money stays held. */
@SpringBootTest
@AutoConfigureMockMvc
class PaymentApiHardCase2Test {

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
    @Autowired PaymentRepositoryPort payments;

    @MockBean BillerGatewayPort billerGateway;

    @BeforeEach
    void billerDoesNotAnswer() {
        when(billerGateway.submitPayment(any(), any(), any(), any(), any()))
                .thenReturn(BillerPaymentResult.timeout("no answer within 10 seconds"));
    }

    @Test
    void timeoutBecomesUnknownAndKeepsTheHold() throws Exception {
        RegisteredCustomer customer = customers.register("Hard Case Two", uniquePhone(), null);
        wallet.credit(
                customer.walletId(),
                new BigDecimal("500.00"),
                "TOP_UP",
                "seed-" + UUID.randomUUID());

        MvcResult result =
                mvc.perform(
                                post("/api/v1/payments")
                                        .header("Idempotency-Key", "hc2-" + UUID.randomUUID())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body(customer)))
                        .andExpect(status().isCreated())
                        .andReturn();

        var body = json.readTree(result.getResponse().getContentAsString());
        UUID paymentId = UUID.fromString(body.get("paymentId").asText());
        assertThat(body.get("status").asText()).isEqualTo("UNKNOWN");
        assertThat(body.get("message").asText()).contains("processed");

        Balances balances = wallet.getBalances(customer.walletId());
        assertThat(balances.available()).isEqualByComparingTo("400.00");
        assertThat(balances.held()).isEqualByComparingTo("100.00");

        Payment stored = payments.findById(paymentId).orElseThrow();
        assertThat(stored.getStatus().name()).isEqualTo("UNKNOWN");
        assertThat(stored.getNextRetryAt()).isNotNull();

        mvc.perform(get("/api/v1/payments/{id}", paymentId))
                .andExpect(status().isOk())
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers
                                .jsonPath("$.status")
                                .value("UNKNOWN"));
    }

    private String body(RegisteredCustomer customer) throws Exception {
        return json.writeValueAsString(
                Map.of(
                        "customerId", customer.customerId().toString(),
                        "walletId", customer.walletId().toString(),
                        "billerId", UUID.randomUUID().toString(),
                        "serviceId", UUID.randomUUID().toString(),
                        "billAmount", "100.00"));
    }

    private String uniquePhone() {
        return String.format("011%08d", Math.abs(System.nanoTime() % 100_000_000L));
    }
}
