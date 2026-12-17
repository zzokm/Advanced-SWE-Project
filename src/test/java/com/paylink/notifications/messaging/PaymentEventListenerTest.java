package com.paylink.notifications.messaging;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.paylink.common.events.EventEnvelope;
import com.paylink.common.events.EventNames;
import com.paylink.common.events.PaymentCompletedPayload;
import com.paylink.common.events.PaymentFailedPayload;
import com.paylink.notifications.api.NotificationPort;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The listener routes each event to the Notifications module by its name. */
class PaymentEventListenerTest {

    private final ObjectMapper mapper =
            JsonMapper.builder()
                    .findAndAddModules()
                    .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                    .build();
    private final NotificationPort notifications = mock(NotificationPort.class);
    private final PaymentEventListener listener = new PaymentEventListener(notifications, mapper);

    private EventEnvelope<JsonNode> envelope(UUID eventId, String eventName, Object payload) {
        return new EventEnvelope<>(
                eventId,
                eventName,
                1,
                OffsetDateTime.parse("2026-12-13T10:00:00Z"),
                mapper.valueToTree(payload));
    }

    @Test
    @DisplayName("payment.completed reaches notifyPaymentCompleted with its payload")
    void completedIsRouted() throws Exception {
        UUID eventId = UUID.randomUUID();
        PaymentCompletedPayload payload =
                new PaymentCompletedPayload(
                        UUID.randomUUID(),
                        "PAY-1",
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        null,
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "350.00",
                        "2.50",
                        "352.50",
                        null,
                        "SYNC",
                        OffsetDateTime.parse("2026-12-13T10:00:00Z"));

        listener.onEvent(envelope(eventId, EventNames.PAYMENT_COMPLETED, payload));

        verify(notifications).notifyPaymentCompleted(eventId, payload);
    }

    @Test
    @DisplayName("payment.failed reaches notifyPaymentFailed with its payload")
    void failedIsRouted() throws Exception {
        UUID eventId = UUID.randomUUID();
        PaymentFailedPayload payload =
                new PaymentFailedPayload(
                        UUID.randomUUID(),
                        "PAY-2",
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        null,
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "350.00",
                        "2.50",
                        "352.50",
                        "BILLER_REFUSED",
                        "refused",
                        "SYNC",
                        OffsetDateTime.parse("2026-12-13T10:00:00Z"));

        listener.onEvent(envelope(eventId, EventNames.PAYMENT_FAILED, payload));

        verify(notifications).notifyPaymentFailed(eventId, payload);
    }

    @Test
    @DisplayName("An event this module does not handle is ignored")
    void unknownEventIsIgnored() throws Exception {
        listener.onEvent(envelope(UUID.randomUUID(), "payment.something-else", new Object[0]));

        verifyNoInteractions(notifications);
    }
}
