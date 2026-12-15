package com.paylink.reconciliation.port;

import java.math.BigDecimal;
import java.util.UUID;

/** Read-only view of a payment. {@code billAmount} is the amount without the service fee. */
public record PaymentSnapshot(
        UUID paymentId, String paymentReference, PaymentOutcome outcome, BigDecimal billAmount) {}
