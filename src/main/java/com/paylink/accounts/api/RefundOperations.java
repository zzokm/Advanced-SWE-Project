package com.paylink.accounts.api;

import java.util.UUID;

/**
 * Wallet side of an approved refund of a completed payment (FR-27, R-REF-01).
 *
 * <p>Rules: only a payment whose held money was charged can be refunded; the customer gets back the
 * full amount that was charged (bill plus fee); the credit is written once as a REFUND ledger line,
 * so approving the same refund twice never pays twice; the original payment stays COMPLETED.
 */
public interface RefundOperations {

    /**
     * Credits the wallet with the full charged amount of the payment.
     *
     * @param paymentId the completed payment being refunded
     * @param refundId the reference of the refund request; repeating a call with the same id returns
     *     {@link RefundResult#ALREADY_REFUNDED} and moves no money
     * @throws IllegalArgumentException if the payment has no hold
     * @throws IllegalStateException if the payment was not charged, or was already refunded under a
     *     different refund id
     */
    RefundResult refundCompletedPayment(UUID paymentId, UUID refundId);
}
