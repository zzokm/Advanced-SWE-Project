package com.paylink.common.events.rabbit;

import com.paylink.common.events.EventEnvelope;
import com.paylink.common.events.EventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Sends events to the {@code paylink.events} exchange, using the event name as routing key. */
@Component
class RabbitEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    RabbitEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void publish(EventEnvelope<?> event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            send(event);
                        }
                    });
        } else {
            send(event);
        }
    }

    private void send(EventEnvelope<?> event) {
        try {
            rabbitTemplate.convertAndSend(RabbitEventConfig.EXCHANGE, event.eventName(), event);
        } catch (AmqpException ex) {
            // The payment is already stored. Reconciliation works from the database (ADR-002).
            log.error("Could not publish event {} ({})", event.eventName(), event.eventId(), ex);
        }
    }
}
