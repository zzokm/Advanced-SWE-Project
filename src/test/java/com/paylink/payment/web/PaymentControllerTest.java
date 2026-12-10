package com.paylink.payment.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.payment.api.PaymentResult;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.service.IdempotencyConflictException;
import com.paylink.payment.service.PaymentNotFoundException;
import com.paylink.payment.service.PaymentService;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PaymentController.class)
class PaymentControllerTest {

    private static final UUID PAYMENT_ID =
            UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Autowired MockMvc mvc;

    @MockBean PaymentService payments;

    @Test
    void initiateReturnsCreatedPayment() throws Exception {
        when(payments.initiate(any()))
                .thenReturn(
                        new PaymentResult(
                                PAYMENT_ID,
                                "PAY-1",
                                PaymentStatus.COMPLETED,
                                new BigDecimal("100.00"),
                                new BigDecimal("2.50"),
                                new BigDecimal("102.50"),
                                "Payment completed"));

        mvc.perform(
                        post("/api/v1/payments")
                                .header("Idempotency-Key", "key-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentId").value(PAYMENT_ID.toString()))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.totalAmount").value(102.5));
    }

    @Test
    void missingIdempotencyKeyIsA400() throws Exception {
        mvc.perform(
                        post("/api/v1/payments")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingAmountIsA400() throws Exception {
        mvc.perform(
                        post("/api/v1/payments")
                                .header("Idempotency-Key", "key-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body().replace(",\"billAmount\":\"100.00\"", "")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reusedKeyWithDifferentPayloadIsA409() throws Exception {
        when(payments.initiate(any()))
                .thenThrow(new IdempotencyConflictException("key reused with a different payload"));

        mvc.perform(
                        post("/api/v1/payments")
                                .header("Idempotency-Key", "key-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body()))
                .andExpect(status().isConflict());
    }

    @Test
    void unknownPaymentIsA404() throws Exception {
        when(payments.getById(PAYMENT_ID)).thenThrow(new PaymentNotFoundException(PAYMENT_ID));

        mvc.perform(get("/api/v1/payments/{id}", PAYMENT_ID))
                .andExpect(status().isNotFound());
    }

    private String body() {
        return "{\"customerId\":\"22222222-2222-2222-2222-222222222222\","
                + "\"walletId\":\"33333333-3333-3333-3333-333333333333\","
                + "\"billerId\":\"44444444-4444-4444-4444-444444444444\","
                + "\"serviceId\":\"55555555-5555-5555-5555-555555555555\","
                + "\"billAmount\":\"100.00\"}";
    }
}
