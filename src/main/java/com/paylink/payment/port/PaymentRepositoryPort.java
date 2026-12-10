package com.paylink.payment.port;

import com.paylink.payment.domain.Payment;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepositoryPort {
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    Optional<Payment> findById(UUID paymentId);

    Payment save(Payment payment);

    /** UNKNOWN payments whose next retry time has arrived, oldest first. */
    List<Payment> findDueUnknown(OffsetDateTime now, int limit);

    /** How many payments this customer started since a moment, for the velocity rule. */
    long countByCustomerSince(UUID customerId, OffsetDateTime since);
}
