package com.paylink.notifications.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.common.events.EventNames;
import com.paylink.common.events.PaymentCompletedPayload;
import com.paylink.notifications.config.NotificationProperties;
import com.paylink.notifications.domain.AttemptResult;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.domain.NotificationStatus;
import com.paylink.notifications.persistence.NotificationAttemptEntity;
import com.paylink.notifications.persistence.NotificationAttemptRepository;
import com.paylink.notifications.persistence.NotificationMessageEntity;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import com.paylink.notifications.port.Contact;
import com.paylink.notifications.port.NotificationProviderPort;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Review fix: an event is processed atomically and can be resumed. A failure while storing leaves
 * nothing behind and reaches the broker. A provider failure never does.
 */
@SpringBootTest
class PaymentNotificationRecoveryTest {

    @Autowired NotificationMessageRepository messages;
    @Autowired NotificationAttemptRepository attempts;
    @Autowired PlatformTransactionManager transactionManager;

    private final ScriptedProvider push = ScriptedProvider.succeeding(NotificationChannel.PUSH);
    private final ScriptedProvider sms = ScriptedProvider.succeeding(NotificationChannel.SMS);
    private final ScriptedProvider email = ScriptedProvider.succeeding(NotificationChannel.EMAIL);

    private PaymentNotificationService service(
            NotificationTemplates templates, List<NotificationProviderPort> providers) {
        NotificationDeliveryService delivery =
                new NotificationDeliveryService(
                        providers, messages, attempts, NotificationProperties.defaults());
        return new PaymentNotificationService(
                customerId -> new Contact("+201111111111", "a@b.c"),
                billerId -> "ElectroCo",
                templates,
                messages,
                delivery,
                transactionManager);
    }

    private PaymentNotificationService serviceWithWorkingProviders() {
        return service(
                new NotificationTemplates(NotificationProperties.defaults()),
                List.of(push, sms, email));
    }

    private static PaymentCompletedPayload completed(UUID paymentId, UUID customerId) {
        return new PaymentCompletedPayload(
                paymentId,
                "PAY-300",
                customerId,
                UUID.randomUUID(),
                null,
                UUID.randomUUID(),
                UUID.randomUUID(),
                "350.00",
                "2.50",
                "352.50",
                null,
                "SYNC",
                OffsetDateTime.parse("2026-12-14T10:00:00Z"));
    }

    private NotificationMessageEntity pendingSms(UUID paymentId, UUID customerId) {
        return messages.save(
                new NotificationMessageEntity(
                        UUID.randomUUID(),
                        EventNames.PAYMENT_COMPLETED,
                        paymentId,
                        customerId,
                        NotificationChannel.SMS,
                        "payment-completed-sms",
                        "+201111111111",
                        "earlier text"));
    }

    private NotificationMessageEntity smsOf(UUID paymentId) {
        return messages.findByPaymentId(paymentId).stream()
                .filter(message -> message.getChannel() == NotificationChannel.SMS)
                .findFirst()
                .orElseThrow();
    }

    /** Renders normally except for the second message, to simulate a failure while storing. */
    private static class FailingOnSecondRender extends NotificationTemplates {

        private int renders;

        FailingOnSecondRender() {
            super(NotificationProperties.defaults());
        }

        @Override
        public String render(String templateKey, Map<String, String> values) {
            if (++renders == 2) {
                throw new IllegalStateException("processing failure while storing");
            }
            return super.render(templateKey, values);
        }
    }

    @Test
    @DisplayName("A failure while storing leaves no partial result and reaches the broker")
    void failureWhileStoringIsAtomicAndPropagated() {
        UUID paymentId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        PaymentNotificationService service =
                service(new FailingOnSecondRender(), List.of(push, sms, email));

        assertThatThrownBy(
                        () ->
                                service.notifyPaymentCompleted(
                                        UUID.randomUUID(), completed(paymentId, customerId)))
                .isInstanceOf(IllegalStateException.class);

        assertThat(messages.findByPaymentId(paymentId)).isEmpty();
        assertThat(push.calls() + sms.calls() + email.calls()).isZero();
    }

    @Test
    @DisplayName("A message left Pending by an interrupted run is sent when the event is redelivered")
    void pendingMessageIsResumed() {
        UUID paymentId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        pendingSms(paymentId, customerId);

        serviceWithWorkingProviders()
                .notifyPaymentCompleted(UUID.randomUUID(), completed(paymentId, customerId));

        assertThat(messages.findByPaymentId(paymentId)).hasSize(3);
        NotificationMessageEntity sms = smsOf(paymentId);
        assertThat(sms.getStatus()).isEqualTo(NotificationStatus.DELIVERED);
        assertThat(sms.getBody()).isEqualTo("earlier text");
    }

    @Test
    @DisplayName("A resumed message continues its attempt numbering")
    void resumedMessageContinuesAttemptNumbering() {
        UUID paymentId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        NotificationMessageEntity interrupted = pendingSms(paymentId, customerId);
        attempts.save(
                new NotificationAttemptEntity(
                        interrupted.getId(), 1, AttemptResult.FAILED, "provider down"));

        serviceWithWorkingProviders()
                .notifyPaymentCompleted(UUID.randomUUID(), completed(paymentId, customerId));

        assertThat(attempts.findByMessageIdOrderByAttemptNumber(interrupted.getId()))
                .extracting(NotificationAttemptEntity::getAttemptNumber)
                .containsExactly(1, 2);
        assertThat(smsOf(paymentId).getStatus()).isEqualTo(NotificationStatus.DELIVERED);
    }

    @Test
    @DisplayName("A message that is already Delivered is not sent again")
    void deliveredMessageIsNotResent() {
        UUID paymentId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        NotificationMessageEntity delivered = pendingSms(paymentId, customerId);
        delivered.markDelivered();
        messages.save(delivered);

        serviceWithWorkingProviders()
                .notifyPaymentCompleted(UUID.randomUUID(), completed(paymentId, customerId));

        assertThat(sms.calls()).isZero();
        assertThat(push.calls()).isEqualTo(1);
        assertThat(email.calls()).isEqualTo(1);
    }

    @Test
    @DisplayName("Provider failures are recorded as Undelivered and never thrown")
    void providerFailuresStayIsolated() {
        UUID paymentId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        PaymentNotificationService service =
                service(
                        new NotificationTemplates(NotificationProperties.defaults()),
                        List.of(
                                ScriptedProvider.alwaysFailing(NotificationChannel.PUSH),
                                ScriptedProvider.alwaysFailing(NotificationChannel.SMS),
                                ScriptedProvider.alwaysFailing(NotificationChannel.EMAIL)));

        assertThatCode(
                        () ->
                                service.notifyPaymentCompleted(
                                        UUID.randomUUID(), completed(paymentId, customerId)))
                .doesNotThrowAnyException();

        assertThat(messages.findByPaymentId(paymentId))
                .hasSize(3)
                .extracting(NotificationMessageEntity::getStatus)
                .containsOnly(NotificationStatus.UNDELIVERED);
    }
}
