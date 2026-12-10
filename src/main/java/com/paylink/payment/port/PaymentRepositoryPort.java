package com.paylink.payment.port;

import com.paylink.payment.domain.Payment;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepositoryPort {
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    Optional<Payment> findById(UUID paymentId);

    Payment save(Payment payment);
}
