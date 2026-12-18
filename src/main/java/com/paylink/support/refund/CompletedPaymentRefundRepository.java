package com.paylink.support.refund;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface CompletedPaymentRefundRepository extends JpaRepository<CompletedPaymentRefund, UUID> {
    Optional<CompletedPaymentRefund> findByPaymentIdAndCustomerId(UUID paymentId, UUID customerId);
    Page<CompletedPaymentRefund> findByStatusOrderByCreatedAtDesc(CompletedPaymentRefund.Status status, Pageable pageable);
    Page<CompletedPaymentRefund> findByCustomerIdOrderByCreatedAtDesc(UUID customerId, Pageable pageable);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from CompletedPaymentRefund r where r.id = :id")
    Optional<CompletedPaymentRefund> lockById(@Param("id") UUID id);
}
