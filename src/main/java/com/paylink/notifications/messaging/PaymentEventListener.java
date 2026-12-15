package com.paylink.notifications.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.common.events.EventEnvelope;
import com.paylink.common.events.EventNames;
import com.paylink.common.events.PaymentCompletedPayload;
import com.paylink.common.events.PaymentFailedPayload;
import com.paylink.common.events.rabbit.RabbitEventConfig;
import com.paylink.notifications.api.NotificationPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * The Observer side of payment events: reads the notifications queue and routes each event by name.
 * A message that cannot be handled is rejected and moves to the dead-letter queue (ADR-004).
 */
@Component
public class PaymentEventListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventListener.class);

    private final NotificationPort notifications;
    private final ObjectMapper objectMapper;

    public PaymentEventListener(NotificationPort notifications, ObjectMapper objectMapper) {
        this.notifications = notifications;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitEventConfig.NOTIFICATIONS_QUEUE)
    public void onEvent(EventEnvelope<JsonNode> event) throws JsonProcessingException {
        switch (event.eventName()) {
            case EventNames.PAYMENT_COMPLETED ->
                    notifications.notifyPaymentCompleted(
                            event.eventId(),
                            objectMapper.treeToValue(
                                    event.payload(), PaymentCompletedPayload.class));
            case EventNames.PAYMENT_FAILED ->
                    notifications.notifyPaymentFailed(
                            event.eventId(),
                            objectMapper.treeToValue(event.payload(), PaymentFailedPayload.class));
            default -> log.warn("Ignoring event {} ({})", event.eventName(), event.eventId());
        }
    }
}
