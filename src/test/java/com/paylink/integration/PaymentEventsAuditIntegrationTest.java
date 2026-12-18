package com.paylink.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.accounts.api.HoldResult;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.audit.api.AuditPort;
import com.paylink.audit.persistence.AuditLogRepository;
import com.paylink.common.events.EventEnvelope;
import com.paylink.common.events.EventNames;
import com.paylink.common.events.EventPublisher;
import com.paylink.notifications.config.NotificationProperties;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.domain.NotificationStatus;
import com.paylink.notifications.messaging.PaymentEventListener;
import com.paylink.notifications.persistence.NotificationAttemptRepository;
import com.paylink.notifications.persistence.NotificationMessageEntity;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import com.paylink.notifications.port.NotificationProviderPort;
import com.paylink.notifications.service.NotificationDeliveryService;
import com.paylink.payment.api.PaymentCommand;
import com.paylink.payment.api.PaymentResult;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.BillerGatewayPort;
import com.paylink.payment.port.BillerGatewayPort.BillerPaymentResult;
import com.paylink.payment.port.BillerGatewayPort.BillerPaymentStatus;
import com.paylink.payment.port.CallbackStatePort;
import com.paylink.payment.port.CallbackStatePort.ApplyStatus;
import com.paylink.payment.port.CallbackStatePort.CallbackCommand;
import com.paylink.payment.port.CallbackStatePort.CallbackOutcome;
import com.paylink.payment.port.FeeCalculationPort;
import com.paylink.payment.port.FraudCheckPort;
import com.paylink.payment.port.FraudCheckPort.FraudDecision;
import com.paylink.payment.port.PaymentLimitPort;
import com.paylink.payment.port.PaymentRepositoryPort;
import com.paylink.payment.service.PaymentService;
import com.paylink.payment.service.TopUpNetCallbackAuditService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.mockito.Mockito;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifies A-EVT-01 (payment lifecycle events -> Notifications listener), A-AUD-01 (payment audit
 * trail), and A-CB-01 (duplicate-safe TopUpNet callback audit/event convention).
 */
@SpringBootTest
@Transactional
class PaymentEventsAuditIntegrationTest {

    @TestConfiguration
    static class CapturingBrokerConfig {
        @Bean
        @Primary
        RecordingEventPublisher recordingEventPublisher(
                PaymentEventListener listener, ObjectMapper objectMapper) {
            return new RecordingEventPublisher(listener, objectMapper);
        }
    }

    static class RecordingEventPublisher implements EventPublisher {
        private final PaymentEventListener listener;
        private final ObjectMapper objectMapper;
        final List<EventEnvelope<?>> published = new ArrayList<>();

        RecordingEventPublisher(PaymentEventListener listener, ObjectMapper objectMapper) {
            this.listener = listener;
            this.objectMapper = objectMapper;
        }

        @Override
        public void publish(EventEnvelope<?> event) {
            published.add(event);
            if (EventNames.PAYMENT_COMPLETED.equals(event.eventName())
                    || EventNames.PAYMENT_FAILED.equals(event.eventName())) {
                try {
                    JsonNode payloadNode = objectMapper.valueToTree(event.payload());
                    listener.onEvent(
                            new EventEnvelope<>(
                                    event.eventId(),
                                    event.eventName(),
                                    event.eventVersion(),
                                    event.occurredAt(),
                                    payloadNode));
                } catch (Exception e) {
                    throw new IllegalStateException("Failed to dispatch event to listener", e);
                }
            }
        }
    }

    @MockBean WalletOperations wallet;
    @MockBean com.paylink.accounts.api.RefundOperations refundOperations;
    @MockBean FraudCheckPort fraud;
    @MockBean FeeCalculationPort fees;
    @MockBean BillerGatewayPort billerGateway;
    @MockBean PaymentLimitPort limits;

    @Autowired PaymentService paymentService;
    @Autowired RecordingEventPublisher recordingEvents;
    @Autowired AuditLogRepository auditLogs;
    @Autowired NotificationMessageRepository notifications;
    @Autowired NotificationAttemptRepository notificationAttempts;
    @Autowired AuditPort auditPort;
    @Autowired CallbackStatePort callbackStatePort;
    @Autowired PaymentRepositoryPort payments;
    @Autowired Clock clock;

    @BeforeEach
    void setUpMocks() {
        recordingEvents.published.clear();
        when(fraud.evaluate(any())).thenReturn(FraudDecision.allow());
        when(fees.calculateFee(any(), any(), any())).thenReturn(new BigDecimal("2.50"));
        when(limits.violation(any())).thenReturn(Optional.empty());
        when(wallet.hold(any(), any(), any())).thenReturn(HoldResult.HELD);
    }

    @Test
    @DisplayName("A-EVT-01 & A-AUD-01: completed payment publishes event, triggers notification, and writes audit")
    void completedPaymentPublishesEventTriggersNotificationAndAudits() {
        when(billerGateway.submitPayment(any(), any(), any(), any(), any()))
                .thenReturn(
                        new BillerPaymentResult(
                                BillerPaymentStatus.CONFIRMED, "EXT-OK-1", null, null));

        PaymentResult result =
                paymentService.initiate(
                        new PaymentCommand(
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                new BigDecimal("100.00"),
                                "evt-aud-ok-" + UUID.randomUUID(),
                                null,
                                Map.of("meterNumber", "M-100")));

        assertThat(result.status()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(recordingEvents.published)
                .anySatisfy(
                        env -> assertThat(env.eventName()).isEqualTo(EventNames.PAYMENT_COMPLETED));
        assertThat(auditLogs.findByEntityId(result.paymentId()))
                .anySatisfy(entry -> assertThat(entry.getAction()).isEqualTo("PAYMENT_COMPLETED"));
        assertThat(notifications.findByPaymentId(result.paymentId())).isNotEmpty();
    }

    @Test
    @DisplayName("A-EVT-01 & A-AUD-01: refused payment publishes payment.failed, notifies, and writes audit")
    void refusedPaymentPublishesFailedEventAndAudits() {
        when(billerGateway.submitPayment(any(), any(), any(), any(), any()))
                .thenReturn(
                        new BillerPaymentResult(
                                BillerPaymentStatus.REFUSED, null, "BILLER_REFUSED", "Declined"));

        PaymentResult result =
                paymentService.initiate(
                        new PaymentCommand(
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                new BigDecimal("50.00"),
                                "evt-aud-fail-" + UUID.randomUUID(),
                                null,
                                Map.of("meterNumber", "M-FAIL")));

        assertThat(result.status()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(recordingEvents.published)
                .anySatisfy(env -> assertThat(env.eventName()).isEqualTo(EventNames.PAYMENT_FAILED));
        assertThat(auditLogs.findByEntityId(result.paymentId()))
                .anySatisfy(
                        entry ->
                                assertThat(entry.getAction())
                                        .isEqualTo("PAYMENT_FAILED_REFUNDED"));
        assertThat(notifications.findByPaymentId(result.paymentId())).isNotEmpty();
    }

    @Test
    @DisplayName("A-CB-01 (hard case #6): duplicate callback audits once and publishes at most one event")
    void duplicateCallbackPublishesOnceAndAuditsDuplicate() {
        TopUpNetCallbackAuditService callbackService =
                new TopUpNetCallbackAuditService(
                        callbackStatePort, auditPort, recordingEvents, clock);

        String eventId = "cb-evt-" + UUID.randomUUID();
        String paymentRef = "PAY-CB-" + UUID.randomUUID();
        Payment payment = pendingPayment(paymentRef, "TOPUP-EXT-1");
        payments.save(payment);
        CallbackCommand command =
                new CallbackCommand(
                        eventId,
                        paymentRef,
                        CallbackOutcome.COMPLETED,
                        "TOPUP-EXT-1",
                        null,
                        null);

        var first = callbackService.handleVerifiedCallback(command);
        var duplicate = callbackService.handleVerifiedCallback(command);

        assertThat(first.duplicate()).isFalse();
        assertThat(first.applyStatus()).isEqualTo(ApplyStatus.APPLIED);
        assertThat(duplicate.duplicate()).isTrue();
        assertThat(payments.findById(payment.getId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.COMPLETED);
        Mockito.verify(wallet, Mockito.times(1)).charge(payment.getId());
        assertThat(recordingEvents.published).hasSize(1);
        assertThat(recordingEvents.published.getFirst().eventName())
                .isEqualTo(EventNames.PAYMENT_COMPLETED);

        assertThat(auditLogs.findByEntityId(payment.getId()))
                .extracting(e -> e.getAction())
                .contains("CALLBACK_PROCESSED", "CALLBACK_DUPLICATE_IGNORED");
    }

    @Test
    @DisplayName("A-CB-01 (hard case #6): a second callback event for a final payment is ignored")
    void secondCallbackEventForFinalPaymentIsIgnored() {
        TopUpNetCallbackAuditService callbackService =
                new TopUpNetCallbackAuditService(
                        callbackStatePort, auditPort, recordingEvents, clock);
        String paymentRef = "PAY-CB-DUP-" + UUID.randomUUID();
        Payment payment = pendingPayment(paymentRef, "TOPUP-EXT-DUP");
        payments.save(payment);

        var first =
                callbackService.handleVerifiedCallback(
                        new CallbackCommand(
                                "cb-evt-1-" + UUID.randomUUID(),
                                paymentRef,
                                CallbackOutcome.COMPLETED,
                                "TOPUP-EXT-DUP",
                                null,
                                null));
        var second =
                callbackService.handleVerifiedCallback(
                        new CallbackCommand(
                                "cb-evt-2-" + UUID.randomUUID(),
                                paymentRef,
                                CallbackOutcome.COMPLETED,
                                "TOPUP-EXT-DUP",
                                null,
                                null));

        assertThat(first.duplicate()).isFalse();
        assertThat(second.duplicate()).isTrue();
        assertThat(second.applyStatus()).isEqualTo(ApplyStatus.ALREADY_FINAL);
        Mockito.verify(wallet, Mockito.times(1)).charge(payment.getId());
        assertThat(recordingEvents.published).hasSize(1);
        assertThat(auditLogs.findByEntityId(payment.getId()))
                .extracting(e -> e.getAction())
                .contains("CALLBACK_PROCESSED", "CALLBACK_DUPLICATE_IGNORED");
    }

    private Payment pendingPayment(String reference, String providerReference) {
        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        UUID billerId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        Payment payment =
                new Payment(
                        UUID.randomUUID(),
                        reference,
                        "idem-" + reference,
                        customerId,
                        walletId,
                        billerId,
                        serviceId,
                        null,
                        new BigDecimal("50.00"),
                        new BigDecimal("2.50"),
                        new BigDecimal("52.50"),
                        PaymentStatus.UNKNOWN,
                        OffsetDateTime.now(clock));
        payment.markBillerExternalRef(providerReference);
        return payment;
    }

    @Test
    @DisplayName(
            "A-NOT-01 (hard case #5): notification provider failure retries and marks UNDELIVERED without affecting payment")
    void notificationProviderFailureExhaustsRetriesAndMarksUndelivered() {
        when(billerGateway.submitPayment(any(), any(), any(), any(), any()))
                .thenReturn(
                        new BillerPaymentResult(
                                BillerPaymentStatus.CONFIRMED, "EXT-HC5-1", null, null));

        PaymentResult result =
                paymentService.initiate(
                        new PaymentCommand(
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                new BigDecimal("75.00"),
                                "hc5-" + UUID.randomUUID(),
                                null,
                                Map.of("meterNumber", "M-HC5")));
        assertThat(result.status()).isEqualTo(PaymentStatus.COMPLETED);

        NotificationProviderPort failingSmsProvider =
                new NotificationProviderPort() {
                    @Override
                    public NotificationChannel channel() {
                        return NotificationChannel.SMS;
                    }

                    @Override
                    public void send(String recipient, String message) {
                        throw new IllegalStateException("SMS gateway down");
                    }
                };
        NotificationDeliveryService failingDelivery =
                new NotificationDeliveryService(
                        List.of(failingSmsProvider),
                        notifications,
                        notificationAttempts,
                        new NotificationProperties(
                                2, java.time.Duration.ZERO, Map.of(), Map.of(), java.util.Set.of()));

        NotificationMessageEntity smsMessage =
                new NotificationMessageEntity(
                        UUID.randomUUID(),
                        EventNames.PAYMENT_COMPLETED,
                        result.paymentId(),
                        UUID.randomUUID(),
                        NotificationChannel.SMS,
                        "+201000000000",
                        null,
                        "Payment completed");
        notifications.save(smsMessage);

        NotificationStatus finalStatus = failingDelivery.deliver(smsMessage);
        assertThat(finalStatus).isEqualTo(NotificationStatus.UNDELIVERED);
        assertThat(notificationAttempts.countByMessageId(smsMessage.getId())).isEqualTo(3);
    }
}
