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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Sends one stored message through its channel and records the attempt. A provider failure never
 * reaches the caller.
 *
 * <p>The properties are injected now because the retry rules of FR-23 use them.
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
        String error = trySend(message);
        attempts.save(
                new NotificationAttemptEntity(
                        message.getId(),
                        1,
                        error == null ? AttemptResult.SUCCESS : AttemptResult.FAILED,
                        error));
        if (error == null) {
            message.markDelivered();
        } else {
            message.markUndelivered();
        }
        messages.save(message);
        return message.getStatus();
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
