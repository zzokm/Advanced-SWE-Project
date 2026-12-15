package com.paylink.reconciliation.domain;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** One line of a settlement file: a payment the biller says it received. */
public record SettlementRow(
        String paymentReference,
        String billerReference,
        BigDecimal amount,
        OffsetDateTime paidAt) {}
