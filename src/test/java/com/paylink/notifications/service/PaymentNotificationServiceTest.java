package com.paylink.notifications.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.paylink.common.events.PaymentCompletedPayload;
import com.paylink.common.events.PaymentFailedPayload;
import com.paylink.notifications.api.NotificationPort;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.domain.NotificationStatus;
import com.paylink.notifications.persistence.NotificationMessageEntity;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import com.paylink.notifications.port.Contact;
import com.paylink.notifications.port.RecipientContactPort;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

/** FR-22: payment events become messages on each channel, once. */
@SpringBootTest
class PaymentNotificationServiceTest {

    @Autowired NotificationPort notifications;
    @Autowired NotificationMessageRepository messages;
    @Autowired NotificationTemplates templates;
    @MockBean RecipientContactPort contacts;

    private static PaymentCompletedPayload completed(UUID paymentId, UUID customerId) {
        return new PaymentCompletedPayload(
                paymentId,
                "PAY-100",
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
                OffsetDateTime.parse("2026-12-13T10:00:00Z"));
    }

    private static PaymentFailedPayload failed(UUID paymentId, UUID customerId) {
        return new PaymentFailedPayload(
                paymentId,
                "PAY-200",
                customerId,
                UUID.randomUUID(),
                null,
                UUID.randomUUID(),
                UUID.randomUUID(),
                "350.00",
                "2.50",
                "352.50",
                null,
                "raw biller text",
                "SYNC",
                OffsetDateTime.parse("2026-12-13T10:00:00Z"));
    }

    private NotificationMessageEntity forChannel(UUID paymentId, NotificationChannel channel) {
        return messages.findByPaymentId(paymentId).stream()
                .filter(message -> message.getChannel() == channel)
                .findFirst()
                .orElseThrow();
    }

    @Test
    @DisplayName("A completed payment creates and delivers a push, an SMS and an email")
    void completedPaymentNotifiesEveryChannel() {
        UUID paymentId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        when(contacts.contactFor(customerId)).thenReturn(new Contact("+201111111111", "a@b.c"));

        notifications.notifyPaymentCompleted(UUID.randomUUID(), completed(paymentId, customerId));

        List<NotificationMessageEntity> saved = messages.findByPaymentId(paymentId);
        assertThat(saved)
                .extracting(NotificationMessageEntity::getChannel)
                .containsExactlyInAnyOrder(
                        NotificationChannel.PUSH, NotificationChannel.SMS, NotificationChannel.EMAIL);
        assertThat(saved)
                .extracting(NotificationMessageEntity::getStatus)
                .containsOnly(NotificationStatus.DELIVERED);
        assertThat(forChannel(paymentId, NotificationChannel.SMS).getBody())
                .contains("PAY-100", "350.00", "352.50");
        assertThat(forChannel(paymentId, NotificationChannel.SMS).getRecipient())
                .isEqualTo("+201111111111");
    }

    @Test
    @DisplayName("The same outcome received again creates no second message")
    void duplicateOutcomeIsNotNotifiedTwice() {
        UUID paymentId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        when(contacts.contactFor(customerId)).thenReturn(new Contact("+201111111111", "a@b.c"));

        notifications.notifyPaymentCompleted(UUID.randomUUID(), completed(paymentId, customerId));
        notifications.notifyPaymentCompleted(UUID.randomUUID(), completed(paymentId, customerId));

        assertThat(messages.findByPaymentId(paymentId)).hasSize(3);
    }

    @Test
    @DisplayName("A channel without a recipient is skipped")
    void channelWithoutRecipientIsSkipped() {
        UUID paymentId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        when(contacts.contactFor(customerId)).thenReturn(new Contact("+201111111111", null));

        notifications.notifyPaymentCompleted(UUID.randomUUID(), completed(paymentId, customerId));

        assertThat(
                        messages.findByPaymentId(paymentId).stream()
                                .map(NotificationMessageEntity::getChannel)
                                .collect(Collectors.toSet()))
                .containsExactlyInAnyOrder(NotificationChannel.PUSH, NotificationChannel.SMS);
    }

    @Test
    @DisplayName("A failed payment gives a customer-readable reason, never the raw biller text")
    void failedPaymentUsesReadableReason() {
        UUID paymentId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        when(contacts.contactFor(customerId)).thenReturn(new Contact("+201111111111", "a@b.c"));

        notifications.notifyPaymentFailed(UUID.randomUUID(), failed(paymentId, customerId));

        String sms = forChannel(paymentId, NotificationChannel.SMS).getBody();
        assertThat(sms).contains(templates.reasonFor(null), "352.50", "returned");
        assertThat(sms).doesNotContain("raw biller text");
    }
}
