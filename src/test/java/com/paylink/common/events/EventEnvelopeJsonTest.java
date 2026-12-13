package com.paylink.common.events;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The JSON of an event matches event-contract.md and survives a round trip. */
class EventEnvelopeJsonTest {

    private final ObjectMapper mapper =
            JsonMapper.builder()
                    .findAndAddModules()
                    .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                    .build();

    private EventEnvelope<PaymentFailedPayload> sample() {
        PaymentFailedPayload payload =
                new PaymentFailedPayload(
                        UUID.randomUUID(),
                        "PAY-3f2c9a1e",
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        null,
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "350.00",
                        "2.50",
                        "352.50",
                        null,
                        "Biller refused the payment",
                        "SYNC",
                        OffsetDateTime.parse("2026-12-12T12:03:11Z"));
        return new EventEnvelope<>(
                UUID.randomUUID(),
                EventNames.PAYMENT_FAILED,
                EventEnvelope.CURRENT_VERSION,
                OffsetDateTime.parse("2026-12-12T12:03:12Z"),
                payload);
    }

    @Test
    @DisplayName("Envelope fields, names and money strings match the contract")
    void jsonMatchesContract() throws Exception {
        JsonNode json = mapper.readTree(mapper.writeValueAsString(sample()));

        assertThat(json.get("eventName").asText()).isEqualTo("payment.failed");
        assertThat(json.get("eventVersion").asInt()).isEqualTo(1);
        assertThat(json.get("eventId").asText()).isNotBlank();
        assertThat(json.get("occurredAt").asText()).startsWith("2026-12-12T12:03:12");
        JsonNode payload = json.get("payload");
        assertThat(payload.get("totalAmount").isTextual()).isTrue();
        assertThat(payload.get("totalAmount").asText()).isEqualTo("352.50");
        assertThat(payload.get("paymentReference").asText()).isEqualTo("PAY-3f2c9a1e");
        assertThat(payload.has("failureCode")).isTrue();
        assertThat(payload.get("failureCode").isNull()).isTrue();
    }

    @Test
    @DisplayName("An event written as JSON is read back as the same event")
    void roundTrip() throws Exception {
        EventEnvelope<PaymentFailedPayload> original = sample();

        EventEnvelope<PaymentFailedPayload> read =
                mapper.readValue(
                        mapper.writeValueAsString(original),
                        new TypeReference<EventEnvelope<PaymentFailedPayload>>() {});

        assertThat(read).isEqualTo(original);
    }
}
