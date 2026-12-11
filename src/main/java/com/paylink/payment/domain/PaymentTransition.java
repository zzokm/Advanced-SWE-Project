package com.paylink.payment.domain;

import java.util.Objects;

/** A single allowed state transition. */
public record PaymentTransition(PaymentStatus from, PaymentStatus to, String reason) {

    public PaymentTransition {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("reason is required");
        }
    }
}
