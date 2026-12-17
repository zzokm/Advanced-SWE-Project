package com.paylink.payment.port;

import com.paylink.payment.domain.Payment;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepositoryPort {
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    Optional<Payment> findById(UUID paymentId);

    /** Looks up a payment by the PayLink reference sent to the biller. */
    default Optional<Payment> findByReference(String reference) {
        return Optional.empty();
    }

    /** Looks up a payment by the biller/provider reference stored after an accepted request. */
    default Optional<Payment> findByBillerExternalRef(String externalReference) {
        return Optional.empty();
    }

    Payment save(Payment payment);

    /** UNKNOWN payments whose next retry time has arrived, oldest first. */
    List<Payment> findDueUnknown(OffsetDateTime now, int limit);

    /** How many payments this customer started since a moment, for the velocity rule. */
    long countByCustomerSince(UUID customerId, OffsetDateTime since);

    /**
     * Total the customer has committed since a moment, for the daily limit. Rejected and refunded
     * payments do not count because they never took money. {@code excludePaymentId} is the payment
     * being evaluated, which is already stored when the rule runs; null excludes nothing.
     */
    BigDecimal sumSpendSince(UUID customerId, OffsetDateTime since, UUID excludePaymentId);
}
