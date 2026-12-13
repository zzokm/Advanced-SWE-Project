package com.paylink.common.events;

import java.time.OffsetDateTime;
import java.util.UUID;

/** The envelope every event travels in (event-contract.md). */
public record EventEnvelope<T>(
        UUID eventId, String eventName, int eventVersion, OffsetDateTime occurredAt, T payload) {

    public static final int CURRENT_VERSION = 1;

    public static <T> EventEnvelope<T> of(String eventName, T payload) {
        return new EventEnvelope<>(
                UUID.randomUUID(), eventName, CURRENT_VERSION, OffsetDateTime.now(), payload);
    }
}
