package com.paylink.payment.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** State changes of one payment, oldest first (FR-20). */
public interface PaymentTransitionRepository extends JpaRepository<PaymentTransitionEntity, UUID> {

    List<PaymentTransitionEntity> findByPaymentIdOrderByOccurredAtAsc(UUID paymentId);
}
