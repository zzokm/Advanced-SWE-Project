package com.paylink.accounts.web;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionResponse(
        UUID id,
        String type,
        String direction,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount,
        UUID paymentId,
        String reason,
        String reference,
        Instant createdAt) {}
