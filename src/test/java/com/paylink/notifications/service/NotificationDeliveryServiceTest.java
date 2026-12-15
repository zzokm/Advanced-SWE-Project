package com.paylink.notifications.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.paylink.notifications.config.NotificationProperties;
import com.paylink.notifications.domain.AttemptResult;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.domain.NotificationStatus;
import com.paylink.notifications.persistence.NotificationAttemptEntity;
import com.paylink.notifications.persistence.NotificationAttemptRepository;
import com.paylink.notifications.persistence.NotificationMessageEntity;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Delivery of one stored message and the record of its attempt. */
@SpringBootTest
class NotificationDeliveryServiceTest {

    @Autowired NotificationMessageRepository messages;
    @Autowired NotificationAttemptRepository attempts;

    private NotificationMessageEntity newMessage() {
        return messages.save(
                new NotificationMessageEntity(
                        UUID.randomUUID(),
                        "payment.completed",
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        NotificationChannel.SMS,
                        "payment-completed-sms",
                        "+200000000000",
                        "text"));
    }

    private NotificationDeliveryService serviceWith(ScriptedProvider provider) {
        return new NotificationDeliveryService(
                List.of(provider), messages, attempts, NotificationProperties.defaults());
    }

    @Test
    @DisplayName("A message that sends on the first attempt is Delivered with one recorded attempt")
    void deliveredOnFirstAttempt() {
        NotificationMessageEntity message = newMessage();

        NotificationStatus status =
                serviceWith(ScriptedProvider.succeeding(NotificationChannel.SMS)).deliver(message);

        assertThat(status).isEqualTo(NotificationStatus.DELIVERED);
        assertThat(messages.findById(message.getId()).orElseThrow().getStatus())
                .isEqualTo(NotificationStatus.DELIVERED);
        List<NotificationAttemptEntity> recorded =
                attempts.findByMessageIdOrderByAttemptNumber(message.getId());
        assertThat(recorded).hasSize(1);
        assertThat(recorded.get(0).getAttemptNumber()).isEqualTo(1);
        assertThat(recorded.get(0).getResult()).isEqualTo(AttemptResult.SUCCESS);
        assertThat(recorded.get(0).getAttemptedAt()).isNotNull();
    }

    @Test
    @DisplayName("A provider that crashes never throws to the caller")
    void providerCrashDoesNotPropagate() {
        NotificationMessageEntity message = newMessage();
        NotificationDeliveryService service =
                serviceWith(ScriptedProvider.crashing(NotificationChannel.SMS));

        assertThatCode(() -> service.deliver(message)).doesNotThrowAnyException();

        assertThat(messages.findById(message.getId()).orElseThrow().getStatus())
                .isEqualTo(NotificationStatus.UNDELIVERED);
    }
}
