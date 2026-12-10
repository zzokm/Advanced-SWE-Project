package com.paylink.payment.persistence;

import com.paylink.payment.domain.PaymentStatus;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentJpaRepository extends JpaRepository<PaymentEntity, UUID> {

    Optional<PaymentEntity> findByIdempotencyKey(String idempotencyKey);

    List<PaymentEntity> findByStateAndNextRetryAtLessThanEqualOrderByNextRetryAt(
            PaymentStatus state, OffsetDateTime now, Pageable pageable);

    long countByCustomerIdAndCreatedAtAfter(UUID customerId, OffsetDateTime since);
}
