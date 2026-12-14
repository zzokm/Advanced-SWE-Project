package com.paylink.notifications.provider;

import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.port.NotificationDeliveryException;
import com.paylink.notifications.port.NotificationProviderPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Stub provider: writes the message to the log instead of calling an SMS, email or push service. */
public class LoggingNotificationProvider implements NotificationProviderPort {

    private static final Logger log = LoggerFactory.getLogger(LoggingNotificationProvider.class);

    private final NotificationChannel channel;
    private final boolean failing;

    public LoggingNotificationProvider(NotificationChannel channel, boolean failing) {
        this.channel = channel;
        this.failing = failing;
    }

    @Override
    public NotificationChannel channel() {
        return channel;
    }

    @Override
    public void send(String recipient, String body) throws NotificationDeliveryException {
        if (failing) {
            throw new NotificationDeliveryException(channel + " provider is down (stub)");
        }
        log.info("[{} stub] to {}: {}", channel, recipient, body);
    }
}
