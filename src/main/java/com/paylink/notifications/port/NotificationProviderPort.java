package com.paylink.notifications.port;

import com.paylink.notifications.domain.NotificationChannel;

/** Sends one message through one channel. Real SMS, email and push providers plug in here. */
public interface NotificationProviderPort {

    NotificationChannel channel();

    void send(String recipient, String body) throws NotificationDeliveryException;
}
