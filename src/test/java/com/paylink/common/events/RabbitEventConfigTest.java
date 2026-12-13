package com.paylink.common.events.rabbit;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;

/** ADR-004: durable exchange and queues, with a dead-letter queue. No broker is needed. */
class RabbitEventConfigTest {

    private final Declarables topology = new RabbitEventConfig().eventTopology();

    @Test
    @DisplayName("paylink.events is a durable topic exchange")
    void eventsExchange() {
        List<TopicExchange> exchanges = topology.getDeclarablesByType(TopicExchange.class);

        assertThat(exchanges).hasSize(1);
        assertThat(exchanges.get(0).getName()).isEqualTo("paylink.events");
        assertThat(exchanges.get(0).isDurable()).isTrue();
    }

    @Test
    @DisplayName("The notifications queue is durable and dead-letters to its own queue")
    void notificationsQueues() {
        List<Queue> queues = topology.getDeclarablesByType(Queue.class);

        Queue main = queueNamed(queues, "notifications.payment-events");
        Queue deadLetters = queueNamed(queues, "notifications.payment-events.dlq");
        assertThat(main.isDurable()).isTrue();
        assertThat(deadLetters.isDurable()).isTrue();
        assertThat(main.getArguments())
                .containsEntry("x-dead-letter-exchange", "paylink.events.dlx")
                .containsEntry("x-dead-letter-routing-key", "notifications.payment-events.dlq");
    }

    @Test
    @DisplayName("payment.* events are bound to the notifications queue")
    void paymentEventsBinding() {
        List<Binding> bindings = topology.getDeclarablesByType(Binding.class);

        assertThat(bindings)
                .anySatisfy(
                        binding -> {
                            assertThat(binding.getExchange()).isEqualTo("paylink.events");
                            assertThat(binding.getRoutingKey()).isEqualTo("payment.*");
                            assertThat(binding.getDestination())
                                    .isEqualTo("notifications.payment-events");
                        });
    }

    private static Queue queueNamed(List<Queue> queues, String name) {
        return queues.stream()
                .filter(queue -> queue.getName().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Queue not declared: " + name));
    }
}
