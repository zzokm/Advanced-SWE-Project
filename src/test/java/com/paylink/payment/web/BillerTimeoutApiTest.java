package com.paylink.payment.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.service.CustomerService;
import com.paylink.accounts.service.RegisteredCustomer;
import com.paylink.payment.port.BillerGatewayPort;
import com.paylink.payment.port.BillerGatewayPort.BillerPaymentResult;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Hard case #2 for real: the biller takes 12 seconds, the 10-second rule cuts the call and the
 * payment becomes UNKNOWN with the money held. The test shortens the timeout to 300 ms so it does
 * not wait 10 real seconds.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "paylink.payment.biller-timeout-ms=300")
class BillerTimeoutApiTest {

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

    @MockBean BillerGatewayPort billerGateway;

    @Test
    void aBillerThatTakesTwelveSecondsBecomesUnknownInsteadOfBlocking() throws Exception {
        when(billerGateway.submitPayment(any(), any(), any(), any(), any()))
                .thenAnswer(
                        call -> {
                            Thread.sleep(12_000);
                            return BillerPaymentResult.confirmed("TOO-LATE");
                        });
        RegisteredCustomer customer = customers.register("Slow Biller", uniquePhone(), null);
        wallet.credit(
                customer.walletId(),
                new BigDecimal("500.00"),
                "TOP_UP",
                "seed-" + UUID.randomUUID());

        long started = System.nanoTime();
        MvcResult result =
                mvc.perform(
                                post("/api/v1/payments")
                                        .header("Idempotency-Key", "hct-" + UUID.randomUUID())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body(customer)))
                        .andExpect(status().isCreated())
                        .andReturn();
        long elapsedMillis = (System.nanoTime() - started) / 1_000_000;

        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        assertThat(body.get("status").asText()).isEqualTo("UNKNOWN");
        assertThat(body.get("message").asText()).contains("processed");
        // The request returned on the timeout, not after the biller's 12 seconds.
        assertThat(elapsedMillis).isLessThan(5_000);

        Balances balances = wallet.getBalances(customer.walletId());
        assertThat(balances.available()).isEqualByComparingTo("400.00");
        assertThat(balances.held()).isEqualByComparingTo("100.00");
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
        return String.format("015%08d", Math.abs(System.nanoTime() % 100_000_000L));
    }
}
