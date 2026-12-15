package com.paylink.common.events.rabbit;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** RabbitMQ topology and JSON conversion for domain events (ADR-004). */
@Configuration
public class RabbitEventConfig {

    public static final String EXCHANGE = "paylink.events";
    public static final String DEAD_LETTER_EXCHANGE = "paylink.events.dlx";

    public static final String NOTIFICATIONS_QUEUE = "notifications.payment-events";
    public static final String NOTIFICATIONS_DEAD_LETTER_QUEUE =
            "notifications.payment-events.dlq";
    public static final String PAYMENT_EVENTS_ROUTING_KEY = "payment.*";

    public static final String RECONCILIATION_QUEUE = "reconciliation.settlement-received";
    public static final String RECONCILIATION_DEAD_LETTER_QUEUE =
            "reconciliation.settlement-received.dlq";
    public static final String SETTLEMENT_RECEIVED_ROUTING_KEY = "settlement.received";

    /**
     * Exchange, queues and bindings. A message that a consumer keeps rejecting is moved to the
     * dead-letter queue of its own consumer instead of blocking the queue.
     */
    @Bean
    public Declarables eventTopology() {
        TopicExchange events = new TopicExchange(EXCHANGE, true, false);
        DirectExchange deadLetters = new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);

        Queue notifications = queueWithDeadLetters(NOTIFICATIONS_QUEUE, NOTIFICATIONS_DEAD_LETTER_QUEUE);
        Queue notificationsDeadLetters = QueueBuilder.durable(NOTIFICATIONS_DEAD_LETTER_QUEUE).build();
        Queue reconciliation =
                queueWithDeadLetters(RECONCILIATION_QUEUE, RECONCILIATION_DEAD_LETTER_QUEUE);
        Queue reconciliationDeadLetters =
                QueueBuilder.durable(RECONCILIATION_DEAD_LETTER_QUEUE).build();

        Binding paymentEvents =
                BindingBuilder.bind(notifications).to(events).with(PAYMENT_EVENTS_ROUTING_KEY);
        Binding notificationsDeadLetterBinding =
                BindingBuilder.bind(notificationsDeadLetters)
                        .to(deadLetters)
                        .with(NOTIFICATIONS_DEAD_LETTER_QUEUE);
        Binding settlementEvents =
                BindingBuilder.bind(reconciliation)
                        .to(events)
                        .with(SETTLEMENT_RECEIVED_ROUTING_KEY);
        Binding reconciliationDeadLetterBinding =
                BindingBuilder.bind(reconciliationDeadLetters)
                        .to(deadLetters)
                        .with(RECONCILIATION_DEAD_LETTER_QUEUE);

        return new Declarables(
                events,
                deadLetters,
                notifications,
                notificationsDeadLetters,
                reconciliation,
                reconciliationDeadLetters,
                paymentEvents,
                notificationsDeadLetterBinding,
                settlementEvents,
                reconciliationDeadLetterBinding);
    }

    private static Queue queueWithDeadLetters(String name, String deadLetterQueue) {
        return QueueBuilder.durable(name)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(deadLetterQueue)
                .build();
    }

    /**
     * JSON for events, using Spring Boot's ObjectMapper. The listener's parameter type decides
     * what a message is read as, so consumers need no type header from the publisher.
     */
    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTypePrecedence(Jackson2JavaTypeMapper.TypePrecedence.INFERRED);
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }
}
