package com.paylink.reconciliation.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.common.events.EventEnvelope;
import com.paylink.common.events.EventNames;
import com.paylink.common.events.SettlementReceivedPayload;
import com.paylink.common.events.rabbit.RabbitEventConfig;
import com.paylink.reconciliation.service.ReconciliationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Compares a settlement file when {@code settlement.received} arrives (ADR-004, option A: the
 * listener runs inside the application). Any failure is rejected, so the broker retries and then
 * moves the event to the dead-letter queue.
 */
@Component
public class SettlementReceivedListener {

    private static final Logger log = LoggerFactory.getLogger(SettlementReceivedListener.class);

    private final ReconciliationService reconciliation;
    private final ObjectMapper objectMapper;

    public SettlementReceivedListener(
            ReconciliationService reconciliation, ObjectMapper objectMapper) {
        this.reconciliation = reconciliation;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitEventConfig.RECONCILIATION_QUEUE)
    public void onEvent(EventEnvelope<JsonNode> event) throws JsonProcessingException {
        if (!EventNames.SETTLEMENT_RECEIVED.equals(event.eventName())) {
            log.warn("Ignoring event {} ({})", event.eventName(), event.eventId());
            return;
        }
        SettlementReceivedPayload payload =
                objectMapper.treeToValue(event.payload(), SettlementReceivedPayload.class);
        reconciliation.reconcile(payload.settlementId());
    }
}
