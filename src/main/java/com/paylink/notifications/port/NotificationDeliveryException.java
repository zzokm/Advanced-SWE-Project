package com.paylink.notifications.port;

/** A provider could not send a message. */
public class NotificationDeliveryException extends Exception {

    public NotificationDeliveryException(String message) {
        super(message);
    }
}
