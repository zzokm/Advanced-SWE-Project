package com.paylink.notifications.api;

import com.paylink.common.events.PaymentCompletedPayload;
import com.paylink.common.events.PaymentFailedPayload;
import java.util.UUID;

/**
 * Public interface of the Notifications module (B1-architecture.md). Called when a payment event
 * arrives. A provider outage never reaches the caller: undelivered messages are recorded instead.
 */
public interface NotificationPort {

    void notifyPaymentCompleted(UUID eventId, PaymentCompletedPayload payload);

    void notifyPaymentFailed(UUID eventId, PaymentFailedPayload payload);
}
