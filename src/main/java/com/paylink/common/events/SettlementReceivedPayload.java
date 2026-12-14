package com.paylink.common.events;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Payload of {@code settlement.received}. {@code source} is PULL or MANUAL_IMPORT. */
public record SettlementReceivedPayload(
        UUID settlementId,
        String billerCode,
        LocalDate settlementDate,
        int rowCount,
        String source,
        OffsetDateTime receivedAt) {}
