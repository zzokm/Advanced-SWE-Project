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
 * failure never reaches the caller, so a payment is never affected by it (hard case #5).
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
        int maxAttempts = 1 + Math.max(0, properties.maxRetries());
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            String error = trySend(message);
            attempts.save(
                    new NotificationAttemptEntity(
                            message.getId(),
                            attempt,
                            error == null ? AttemptResult.SUCCESS : AttemptResult.FAILED,
                            error));
            if (error == null) {
                message.markDelivered();
                messages.save(message);
                return NotificationStatus.DELIVERED;
            }
            if (attempt < maxAttempts) {
                Duration delay = properties.retryDelay();
                if (!delay.isZero()) {
                    try {
                        Thread.sleep(delay.toMillis());
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }
        message.markUndelivered();
        messages.save(message);
        return NotificationStatus.UNDELIVERED;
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
            String detail =
                    ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            return detail.length() <= ERROR_MAX_LENGTH
                    ? detail
                    : detail.substring(0, ERROR_MAX_LENGTH);
        }
    }
}
