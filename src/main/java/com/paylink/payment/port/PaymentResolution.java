package com.paylink.payment.port;

/**
 * How the final biller answer reached PayLink. The value is copied into the {@code resolvedBy}
 * field of {@code payment.completed} and {@code payment.failed} (event-contract.md).
 */
public enum PaymentResolution {
    SYNC,
    RETRY,
    CALLBACK,
    RECONCILIATION
}
