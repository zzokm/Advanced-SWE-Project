package com.paylink.accounts.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.TransactionView;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.service.TopUpConflictException;
import com.paylink.accounts.service.TopUpDeclinedException;
import com.paylink.accounts.service.TopUpService;
import com.paylink.accounts.service.WalletHistoryService;
import com.paylink.accounts.service.WalletNotFoundException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(WalletController.class)
class WalletControllerTest {

    @Autowired MockMvc mvc;
    @MockBean WalletOperations wallet;
    @MockBean WalletHistoryService history;
    @MockBean TopUpService topUps;

    private final UUID walletId = UUID.randomUUID();

    @Test
    void balanceIsReturnedAsDecimalStrings() throws Exception {
        when(wallet.getBalances(walletId))
                .thenReturn(new Balances(new BigDecimal("147.50"), new BigDecimal("352.50")));

        mvc.perform(get("/api/v1/wallets/{id}/balance", walletId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("EGP"))
                .andExpect(jsonPath("$.available").value("147.50"))
                .andExpect(jsonPath("$.held").value("352.50"));
    }

    @Test
    void unknownWalletReturns404() throws Exception {
        when(wallet.getBalances(walletId)).thenThrow(new WalletNotFoundException(walletId));

        mvc.perform(get("/api/v1/wallets/{id}/balance", walletId))
                .andExpect(status().isNotFound());
    }

    @Test
    void transactionsAreListed() throws Exception {
        when(history.history(walletId, 0, 20))
                .thenReturn(
                        List.of(
                                new TransactionView(
                                        UUID.randomUUID(),
                                        "TOP_UP",
                                        "CREDIT",
                                        new BigDecimal("500.00"),
                                        null,
                                        "TOP_UP",
                                        "TOPUP-123",
                                        Instant.parse("2026-12-10T10:00:00Z"))));

        mvc.perform(get("/api/v1/wallets/{id}/transactions", walletId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("TOP_UP"))
                .andExpect(jsonPath("$[0].reference").value("TOPUP-123"))
                .andExpect(jsonPath("$[0].amount").value("500.00"));
    }

    @Test
    void topUpReturnsTheNewBalances() throws Exception {
        when(topUps.topUp(any(), any(), any(), any(), any(), any()))
                .thenReturn(new Balances(new BigDecimal("500.00"), new BigDecimal("0.00")));

        mvc.perform(
                        post("/api/v1/wallets/{id}/top-ups", walletId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"amount\":\"500.00\",\"method\":\"CARD\","
                                                + "\"reference\":\"topup-1\",\"cardToken\":\"tok_ok\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value("500.00"));
    }

    @Test
    void declinedCardReturns402() throws Exception {
        when(topUps.topUp(any(), any(), any(), any(), any(), any()))
                .thenThrow(new TopUpDeclinedException());

        mvc.perform(
                        post("/api/v1/wallets/{id}/top-ups", walletId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"amount\":\"500.00\",\"method\":\"CARD\","
                                                + "\"reference\":\"topup-1\",\"cardToken\":\"DECLINED\"}"))
                .andExpect(status().isPaymentRequired());
    }

    @Test
    void reusedTopUpReferenceReturns409() throws Exception {
        when(topUps.topUp(any(), any(), any(), any(), any(), any()))
                .thenThrow(new TopUpConflictException("Credit amount mismatch for reference"));

        mvc.perform(
                        post("/api/v1/wallets/{id}/top-ups", walletId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"amount\":\"500.00\",\"method\":\"CARD\","
                                                + "\"reference\":\"topup-1\",\"cardToken\":\"tok_ok\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void topUpWithoutAmountReturns400() throws Exception {
        mvc.perform(
                        post("/api/v1/wallets/{id}/top-ups", walletId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"method\":\"CARD\",\"reference\":\"topup-1\"}"))
                .andExpect(status().isBadRequest());
    }
}
