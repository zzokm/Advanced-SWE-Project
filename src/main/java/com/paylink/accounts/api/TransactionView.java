package com.paylink.accounts.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** One customer-facing line of the wallet history. */
public record TransactionView(
        UUID id,
        String type,
        String direction,
        BigDecimal amount,
        UUID paymentId,
        String reason,
        String reference,
        Instant createdAt) {}
