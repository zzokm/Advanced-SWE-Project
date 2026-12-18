package com.paylink.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.audit.persistence.AuditLogRepository;
import com.paylink.common.events.EventEnvelope;
import com.paylink.common.events.EventNames;
import com.paylink.common.events.EventPublisher;
import com.paylink.common.events.PaymentCompletedPayload;
import com.paylink.common.events.PaymentFailedPayload;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** End-to-end TopUpNet callback receiver through HMAC verification and payment state update. */
@SpringBootTest(
        properties = {
            "paylink.billers.topupnet.callback-secret=test-callback-secret"
        })
@AutoConfigureMockMvc
@Transactional
class TopUpNetCallbackIntegrationTest {

    private static final String SECRET = "test-callback-secret";
    private static final String SIGNATURE_HEADER = "X-TopUpNet-Signature";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PaymentRepositoryPort payments;
    @Autowired AuditLogRepository auditLogs;
    @Autowired Clock clock;

    @MockBean WalletOperations wallet;
    @MockBean com.paylink.accounts.api.RefundOperations refundOperations;
    @MockBean EventPublisher events;

    @Test
    @DisplayName("FR-14/hard case #6: signed callback completes payment once and duplicate is ignored")
    void signedSuccessCallbackCompletesPaymentOnce() throws Exception {
        Payment payment = pendingPayment("PAY-CB-OK");
        payments.save(payment);
        String body = callbackBody("cb-" + UUID.randomUUID(), payment.getBillerExternalRef(), "SUCCESS", null);

        mvc.perform(callbackRequest(body, sign(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.duplicate").value(false))
                .andExpect(jsonPath("$.applyStatus").value("APPLIED"));

        assertThat(payments.findById(payment.getId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.COMPLETED);
        verify(wallet, times(1)).charge(payment.getId());
        ArgumentCaptor<EventEnvelope<?>> firstEvent = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(events, times(1)).publish(firstEvent.capture());
        assertThat(firstEvent.getValue().eventName()).isEqualTo(EventNames.PAYMENT_COMPLETED);
        PaymentCompletedPayload payload =
                (PaymentCompletedPayload) firstEvent.getValue().payload();
        assertThat(payload.paymentReference()).isEqualTo(payment.getReference());
        assertThat(payload.billerReference()).isEqualTo(payment.getBillerExternalRef());
        assertThat(payload.resolvedBy()).isEqualTo("CALLBACK");

        mvc.perform(callbackRequest(body, sign(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate").value(true))
                .andExpect(jsonPath("$.applyStatus").value("ALREADY_FINAL"));

        verify(wallet, times(1)).charge(payment.getId());
        verify(events, times(1)).publish(any());
        assertThat(auditLogs.findByEntityId(payment.getId()))
                .extracting(entry -> entry.getAction())
                .contains("CALLBACK_PROCESSED", "CALLBACK_DUPLICATE_IGNORED");
    }

    @Test
    @DisplayName("FR-14: signed failed callback refunds held funds and publishes payment.failed")
    void signedFailedCallbackRefundsAndPublishesFailedEvent() throws Exception {
        Payment payment = pendingPayment("PAY-CB-FAIL");
        payments.save(payment);
        String body =
                callbackBody(
                        "cb-" + UUID.randomUUID(),
                        payment.getBillerExternalRef(),
                        "FAILED",
                        "Configured mock refusal");

        mvc.perform(callbackRequest(body, sign(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applyStatus").value("APPLIED"));

        Payment stored = payments.findById(payment.getId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(stored.getFailureCode()).isEqualTo("BILLER_REFUSED");
        assertThat(stored.getFailureReason()).isEqualTo("The biller declined this payment.");
        verify(wallet, times(1)).release(payment.getId());
        ArgumentCaptor<EventEnvelope<?>> event = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(events, times(1)).publish(event.capture());
        assertThat(event.getValue().eventName()).isEqualTo(EventNames.PAYMENT_FAILED);
        PaymentFailedPayload payload = (PaymentFailedPayload) event.getValue().payload();
        assertThat(payload.failureCode()).isEqualTo("BILLER_REFUSED");
        assertThat(payload.failureReason()).isEqualTo("The biller declined this payment.");
        assertThat(payload.resolvedBy()).isEqualTo("CALLBACK");
    }

    @Test
    @DisplayName("FR-14: missing or invalid HMAC signature is rejected without changing payment state")
    void invalidSignatureIsRejected() throws Exception {
        Payment payment = pendingPayment("PAY-CB-BADSIG");
        payments.save(payment);
        String body = callbackBody("cb-" + UUID.randomUUID(), payment.getBillerExternalRef(), "SUCCESS", null);

        mvc.perform(callbackRequest(body, "not-a-valid-signature"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("INVALID_SIGNATURE"));
        mvc.perform(post("/api/v1/callbacks/topupnet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("INVALID_SIGNATURE"));

        assertThat(payments.findById(payment.getId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.UNKNOWN);
        verify(wallet, never()).charge(any());
        verify(events, never()).publish(any());
    }

    @Test
    @DisplayName("FR-14: signed callback for an unknown payment returns 404")
    void unknownPaymentIsRejected() throws Exception {
        String body =
                callbackBody("cb-" + UUID.randomUUID(), "TOPUP-PAY-PAY-" + UUID.randomUUID(), "SUCCESS", null);

        mvc.perform(callbackRequest(body, sign(body)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("PAYMENT_NOT_FOUND"));
        // Retrying the same event id must still fail with 404, not be treated as a duplicate.
        mvc.perform(callbackRequest(body, sign(body)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("PAYMENT_NOT_FOUND"));
        verify(events, never()).publish(any());
    }

    private Payment pendingPayment(String prefix) {
        String reference = prefix + "-" + UUID.randomUUID();
        Payment payment =
                new Payment(
                        UUID.randomUUID(),
                        reference,
                        "idem-" + reference,
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        null,
                        new BigDecimal("50.00"),
                        new BigDecimal("2.50"),
                        new BigDecimal("52.50"),
                        PaymentStatus.UNKNOWN,
                        OffsetDateTime.now(clock));
        payment.markBillerExternalRef("TOPUP-PAY-" + reference);
        return payment;
    }

    private String callbackBody(
            String eventId, String providerReference, String status, String reason)
            throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", eventId);
        payload.put("providerReference", providerReference);
        payload.put("status", status);
        payload.put("reason", reason);
        payload.put("occurredAt", OffsetDateTime.now(clock).toString());
        return mapper.writeValueAsString(payload);
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
            callbackRequest(String body, String signature) {
        return post("/api/v1/callbacks/topupnet")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .header(SIGNATURE_HEADER, signature);
    }

    private static String sign(String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
    }
}
