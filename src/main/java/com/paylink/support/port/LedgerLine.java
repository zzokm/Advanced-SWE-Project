package com.paylink.support.port;

import java.time.Instant;

/** One ledger entry of a payment. Amounts are decimal strings. */
public record LedgerLine(
        Instant createdAt, String type, String direction, String bucket, String amount, String reason) {}
