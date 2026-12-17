package com.paylink.common.events.rabbit;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;

/** ADR-004: the reconciliation queue is durable, bound to settlement.received, with its own DLQ. */
class RabbitReconciliationTopologyTest {

    private final Declarables topology = new RabbitEventConfig().eventTopology();

    @Test
    @DisplayName("The reconciliation queue is durable and dead-letters to its own queue")
    void reconciliationQueues() {
        List<Queue> queues = topology.getDeclarablesByType(Queue.class);

        Queue main = named(queues, "reconciliation.settlement-received");
        Queue deadLetters = named(queues, "reconciliation.settlement-received.dlq");
        assertThat(main.isDurable()).isTrue();
        assertThat(deadLetters.isDurable()).isTrue();
        assertThat(main.getArguments())
                .containsEntry("x-dead-letter-exchange", "paylink.events.dlx")
                .containsEntry("x-dead-letter-routing-key", "reconciliation.settlement-received.dlq");
    }

    @Test
    @DisplayName("settlement.received is bound to the reconciliation queue and to nothing else")
    void settlementEventsBinding() {
        List<Binding> bindings = topology.getDeclarablesByType(Binding.class);

        assertThat(bindings)
                .filteredOn(binding -> "settlement.received".equals(binding.getRoutingKey()))
                .singleElement()
                .satisfies(
                        binding -> {
                            assertThat(binding.getExchange()).isEqualTo("paylink.events");
                            assertThat(binding.getDestination())
                                    .isEqualTo("reconciliation.settlement-received");
                        });
    }

    private static Queue named(List<Queue> queues, String name) {
        return queues.stream()
                .filter(queue -> queue.getName().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Queue not declared: " + name));
    }
}
