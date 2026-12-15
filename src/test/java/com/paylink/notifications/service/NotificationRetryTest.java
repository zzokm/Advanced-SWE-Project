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

/**
 * FR-23 and hard case #5: a failed send is retried up to 3 times, then marked Undelivered, and the
 * payment is never affected.
 */
@SpringBootTest
class NotificationRetryTest {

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

    private NotificationDeliveryService serviceWith(ScriptedProvider provider, int maxRetries) {
        return new NotificationDeliveryService(
                List.of(provider),
                messages,
                attempts,
                NotificationProperties.defaults().withMaxRetries(maxRetries));
    }

    private List<NotificationAttemptEntity> attemptsOf(NotificationMessageEntity message) {
        return attempts.findByMessageIdOrderByAttemptNumber(message.getId());
    }

    @Test
    @DisplayName("Criterion 2: a retry that succeeds ends as Delivered and retrying stops")
    void retrySucceedsOnThirdAttempt() {
        NotificationMessageEntity message = newMessage();
        ScriptedProvider provider = ScriptedProvider.failingTimes(NotificationChannel.SMS, 2);

        NotificationStatus status = serviceWith(provider, 3).deliver(message);

        assertThat(status).isEqualTo(NotificationStatus.DELIVERED);
        assertThat(provider.calls()).isEqualTo(3);
        assertThat(attemptsOf(message))
                .extracting(NotificationAttemptEntity::getResult)
                .containsExactly(AttemptResult.FAILED, AttemptResult.FAILED, AttemptResult.SUCCESS);
    }

    @Test
    @DisplayName("Criteria 3 and 5: after the first attempt and 3 retries it is Undelivered, all recorded")
    void allAttemptsFailEndsUndelivered() {
        NotificationMessageEntity message = newMessage();
        ScriptedProvider provider = ScriptedProvider.alwaysFailing(NotificationChannel.SMS);

        NotificationStatus status = serviceWith(provider, 3).deliver(message);

        assertThat(status).isEqualTo(NotificationStatus.UNDELIVERED);
        assertThat(messages.findById(message.getId()).orElseThrow().getStatus())
                .isEqualTo(NotificationStatus.UNDELIVERED);
        assertThat(provider.calls()).isEqualTo(4);
        List<NotificationAttemptEntity> recorded = attemptsOf(message);
        assertThat(recorded)
                .extracting(NotificationAttemptEntity::getAttemptNumber)
                .containsExactly(1, 2, 3, 4);
        assertThat(recorded)
                .allSatisfy(
                        attempt -> {
                            assertThat(attempt.getResult()).isEqualTo(AttemptResult.FAILED);
                            assertThat(attempt.getAttemptedAt()).isNotNull();
                            assertThat(attempt.getErrorMessage()).isNotBlank();
                        });
    }

    @Test
    @DisplayName("Criterion 6: the retry count comes from configuration")
    void retryCountComesFromConfiguration() {
        NotificationMessageEntity message = newMessage();
        ScriptedProvider provider = ScriptedProvider.alwaysFailing(NotificationChannel.SMS);

        serviceWith(provider, 1).deliver(message);

        assertThat(provider.calls()).isEqualTo(2);
        assertThat(attemptsOf(message)).hasSize(2);
    }

    @Test
    @DisplayName("A message that sends first time is not retried")
    void deliveredFirstTimeNeedsNoRetry() {
        NotificationMessageEntity message = newMessage();
        ScriptedProvider provider = ScriptedProvider.succeeding(NotificationChannel.SMS);

        NotificationStatus status = serviceWith(provider, 3).deliver(message);

        assertThat(status).isEqualTo(NotificationStatus.DELIVERED);
        assertThat(provider.calls()).isEqualTo(1);
    }

    @Test
    @DisplayName("Hard case #5: a provider that crashes is retried and never throws to the caller")
    void crashingProviderIsRetriedAndContained() {
        NotificationMessageEntity message = newMessage();
        ScriptedProvider provider = ScriptedProvider.crashing(NotificationChannel.SMS);
        NotificationDeliveryService service = serviceWith(provider, 3);

        assertThatCode(() -> service.deliver(message)).doesNotThrowAnyException();

        assertThat(provider.calls()).isEqualTo(4);
        assertThat(messages.findById(message.getId()).orElseThrow().getStatus())
                .isEqualTo(NotificationStatus.UNDELIVERED);
    }
}
