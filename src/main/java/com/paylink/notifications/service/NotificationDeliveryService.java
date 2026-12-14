package com.paylink.notifications.service;

import com.paylink.notifications.config.NotificationProperties;
import com.paylink.notifications.domain.AttemptResult;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.domain.NotificationStatus;
import com.paylink.notifications.persistence.NotificationAttemptEntity;
import com.paylink.notifications.persistence.NotificationAttemptRepository;
import com.paylink.notifications.persistence.NotificationMessageEntity;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import com.paylink.notifications.port.NotificationProviderPort;
import java.time.Duration;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Sends one stored message through its channel and records every attempt (FR-23). A failed send is
 * retried up to the configured number of times, then the message is marked Undelivered. A provider
 * failure never reaches the caller, so a payment is never affected by it (hard case #5). Database
 * failures do propagate, so the broker can redeliver the event.
 *
 * <p>A message resumed after an interrupted run continues its attempt numbering after the attempts
 * already recorded.
 */
@Service
public class NotificationDeliveryService {

    private static final int ERROR_MAX_LENGTH = 500;

    private final Map<NotificationChannel, NotificationProviderPort> providers =
            new EnumMap<>(NotificationChannel.class);
    private final NotificationMessageRepository messages;
    private final NotificationAttemptRepository attempts;
    private final NotificationProperties properties;

    public NotificationDeliveryService(
            List<NotificationProviderPort> providerPorts,
            NotificationMessageRepository messages,
            NotificationAttemptRepository attempts,
            NotificationProperties properties) {
        providerPorts.forEach(provider -> providers.put(provider.channel(), provider));
        this.messages = messages;
        this.attempts = attempts;
        this.properties = properties;
    }

    public NotificationStatus deliver(NotificationMessageEntity message) {
        int attemptsAllowed = 1 + Math.max(0, properties.maxRetries());
        int firstAttempt = nextAttemptNumber(message);
        int lastAttempt = firstAttempt + attemptsAllowed - 1;
        for (int attemptNumber = firstAttempt; attemptNumber <= lastAttempt; attemptNumber++) {
            String error = trySend(message);
            recordAttempt(message, attemptNumber, error);
            if (error == null) {
                return finish(message, NotificationStatus.DELIVERED);
            }
            if (attemptNumber < lastAttempt) {
                pauseBeforeRetry();
            }
        }
        return finish(message, NotificationStatus.UNDELIVERED);
    }

    private int nextAttemptNumber(NotificationMessageEntity message) {
        return (int) attempts.countByMessageId(message.getId()) + 1;
    }

    private void recordAttempt(NotificationMessageEntity message, int attemptNumber, String error) {
        AttemptResult result = error == null ? AttemptResult.SUCCESS : AttemptResult.FAILED;
        attempts.save(new NotificationAttemptEntity(message.getId(), attemptNumber, result, error));
    }

    private NotificationStatus finish(NotificationMessageEntity message, NotificationStatus status) {
        if (status == NotificationStatus.DELIVERED) {
            message.markDelivered();
        } else {
            message.markUndelivered();
        }
        messages.save(message);
        return status;
    }

    private void pauseBeforeRetry() {
        Duration delay = properties.retryDelay();
        if (delay.isZero()) {
            return;
        }
        try {
            Thread.sleep(delay.toMillis());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    /** Returns null when the message was sent, otherwise the reason it was not. Never throws. */
    private String trySend(NotificationMessageEntity message) {
        NotificationProviderPort provider = providers.get(message.getChannel());
        if (provider == null) {
            return "No provider for channel " + message.getChannel();
        }
        try {
            provider.send(message.getRecipient(), message.getBody());
            return null;
        } catch (Exception ex) {
            return abbreviate(
                    ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage());
        }
    }

    private static String abbreviate(String text) {
        return text.length() <= ERROR_MAX_LENGTH ? text : text.substring(0, ERROR_MAX_LENGTH);
    }
}
