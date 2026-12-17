package com.paylink.payment.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Biller calls of one payment, oldest first (FR-20). */
public interface BillerCallRepository extends JpaRepository<BillerCallEntity, UUID> {

    List<BillerCallEntity> findByPaymentIdOrderByCalledAtAsc(UUID paymentId);
}
