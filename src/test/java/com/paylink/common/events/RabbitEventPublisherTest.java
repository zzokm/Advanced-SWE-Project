package com.paylink.common.events.rabbit;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.paylink.common.events.EventEnvelope;
import com.paylink.common.events.EventNames;
import com.paylink.common.events.SettlementReceivedPayload;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** ADR-002 and ADR-004: publish after commit, and never fail the caller. */
class RabbitEventPublisherTest {

    private final RabbitTemplate template = mock(RabbitTemplate.class);
    private final RabbitEventPublisher publisher = new RabbitEventPublisher(template);

    private static EventEnvelope<SettlementReceivedPayload> event() {
        return EventEnvelope.of(
                EventNames.SETTLEMENT_RECEIVED,
                new SettlementReceivedPayload(
                        UUID.randomUUID(),
                        "ELECTROCO",
                        LocalDate.parse("2026-12-12"),
                        2,
                        "MANUAL_IMPORT",
                        OffsetDateTime.parse("2026-12-13T01:00:00Z")));
    }

    @Test
    @DisplayName("Without a transaction the event is sent at once to the exchange with its name as key")
    void sendsImmediatelyWithoutTransaction() {
        EventEnvelope<SettlementReceivedPayload> event = event();

        publisher.publish(event);

        verify(template).convertAndSend("paylink.events", "settlement.received", event);
    }

    @Test
    @DisplayName("Inside a transaction the event is sent only after the commit")
    void sendsAfterCommit() {
        EventEnvelope<SettlementReceivedPayload> event = event();
        TransactionSynchronizationManager.initSynchronization();
        try {
            publisher.publish(event);
            verifyNoInteractions(template);

            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);

            verify(template).convertAndSend("paylink.events", "settlement.received", event);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("A broker failure is logged and does not reach the caller")
    void brokerFailureDoesNotThrow() {
        doThrow(new AmqpConnectException(new RuntimeException("broker down")))
                .when(template)
                .convertAndSend(anyString(), anyString(), any(Object.class));

        assertThatCode(() -> publisher.publish(event())).doesNotThrowAnyException();
    }
}
