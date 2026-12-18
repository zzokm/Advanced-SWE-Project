package com.paylink.accounts.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.accounts.api.HoldResult;
import com.paylink.accounts.api.WalletOperations;
import java.math.BigDecimal;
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

/**
 * Wallet slice of the API/database acceptance journey (R-INT-01): register, top up, read the
 * balance and history through the REST API, and check that the database ledger agrees.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WalletApiDatabaseIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired WalletOperations wallet;

    @Test
    void registerTopUpAndHoldAreVisibleThroughTheApiAndTheLedger() throws Exception {
        UUID walletId = registerCustomer();

        assertBalance(walletId, "0.00", "0.00");

        topUp(walletId, "500.00", "it-topup-1").andExpect(status().isOk());
        assertBalance(walletId, "500.00", "0.00");

        // The same reference again must not credit the wallet twice.
        topUp(walletId, "500.00", "it-topup-1").andExpect(status().isOk());
        assertBalance(walletId, "500.00", "0.00");

        mvc.perform(get("/api/v1/wallets/" + walletId + "/transactions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value("500.00"));

        assertThat(ledgerLines(walletId)).isEqualTo(1);

        UUID paymentId = UUID.randomUUID();
        assertThat(wallet.hold(walletId, paymentId, new BigDecimal("352.50")))
                .isEqualTo(HoldResult.HELD);
        assertBalance(walletId, "147.50", "352.50");

        wallet.release(paymentId);
        assertBalance(walletId, "500.00", "0.00");

        // The same reference with a different amount is a conflict, not a second credit.
        topUp(walletId, "700.00", "it-topup-1").andExpect(status().isConflict());
        assertBalance(walletId, "500.00", "0.00");
    }

    @Test
    void aTopUpWithADeclinedCardChangesNothing() throws Exception {
        UUID walletId = registerCustomer();

        mvc.perform(
                        post("/api/v1/wallets/" + walletId + "/top-ups")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"amount\":100.00,\"method\":\"CARD\","
                                                + "\"reference\":\"it-declined-1\","
                                                + "\"cardToken\":\"DECLINED\"}"))
                .andExpect(status().is4xxClientError());

        assertBalance(walletId, "0.00", "0.00");
        assertThat(ledgerLines(walletId)).isZero();
    }

    private UUID registerCustomer() throws Exception {
        String phone = String.format("010%08d", ThreadLocalRandom.current().nextInt(100_000_000));
        String body =
                mvc.perform(
                                post("/api/v1/customers")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                "{\"name\":\"Sara\",\"phone\":\""
                                                        + phone
                                                        + "\",\"email\":\"sara-"
                                                        + phone
                                                        + "@example.com\"}"))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.verificationLevel").value("BASIC"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return UUID.fromString(objectMapper.readTree(body).get("walletId").asText());
    }

    private org.springframework.test.web.servlet.ResultActions topUp(
            UUID walletId, String amount, String reference) throws Exception {
        return mvc.perform(
                post("/api/v1/wallets/" + walletId + "/top-ups")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"amount\":"
                                        + amount
                                        + ",\"method\":\"CARD\",\"reference\":\""
                                        + reference
                                        + "\",\"cardToken\":\"tok_test\"}"));
    }

    private void assertBalance(UUID walletId, String available, String held) throws Exception {
        String body =
                mvc.perform(get("/api/v1/wallets/" + walletId + "/balance"))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        JsonNode json = objectMapper.readTree(body);
        assertThat(new BigDecimal(json.get("available").asText())).isEqualByComparingTo(available);
        assertThat(new BigDecimal(json.get("held").asText())).isEqualByComparingTo(held);
    }

    private long ledgerLines(UUID walletId) {
        Long count =
                jdbc.queryForObject(
                        "select count(*) from ledger_entries where wallet_id = ?",
                        Long.class,
                        walletId);
        return count == null ? 0 : count;
    }
}
