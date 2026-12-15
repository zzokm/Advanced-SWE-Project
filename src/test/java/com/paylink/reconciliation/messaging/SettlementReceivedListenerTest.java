package com.paylink.reconciliation.messaging;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.paylink.common.events.EventEnvelope;
import com.paylink.common.events.EventNames;
import com.paylink.common.events.SettlementReceivedPayload;
import com.paylink.reconciliation.service.ReconciliationService;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The listener hands settlement.received to the comparison and ignores other events. */
class SettlementReceivedListenerTest {

    private final ObjectMapper mapper =
            JsonMapper.builder()
                    .findAndAddModules()
                    .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                    .build();
    private final ReconciliationService reconciliation = mock(ReconciliationService.class);
    private final SettlementReceivedListener listener =
            new SettlementReceivedListener(reconciliation, mapper);

    private EventEnvelope<JsonNode> envelope(String eventName, Object payload) {
        return new EventEnvelope<>(
                UUID.randomUUID(),
                eventName,
                1,
                OffsetDateTime.parse("2026-12-14T01:00:00Z"),
                mapper.valueToTree(payload));
    }

    @Test
    @DisplayName("settlement.received starts the comparison of that settlement file")
    void settlementReceivedIsReconciled() throws Exception {
        UUID settlementId = UUID.randomUUID();
        SettlementReceivedPayload payload =
                new SettlementReceivedPayload(
                        settlementId,
                        "ELECTROCO",
                        LocalDate.parse("2026-12-13"),
                        2,
                        "PULL",
                        OffsetDateTime.parse("2026-12-14T01:00:00Z"));

        listener.onEvent(envelope(EventNames.SETTLEMENT_RECEIVED, payload));

        verify(reconciliation).reconcile(settlementId);
    }

    @Test
    @DisplayName("An event this module does not handle is ignored")
    void otherEventsAreIgnored() throws Exception {
        listener.onEvent(envelope("payment.completed", new Object[0]));

        verifyNoInteractions(reconciliation);
    }
}
