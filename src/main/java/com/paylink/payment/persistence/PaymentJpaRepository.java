package com.paylink.payment.persistence;

import com.paylink.payment.domain.PaymentStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentJpaRepository extends JpaRepository<PaymentEntity, UUID> {

    Optional<PaymentEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<PaymentEntity> findByReference(String reference);

    Optional<PaymentEntity> findFirstByBillerExternalRef(String billerExternalRef);

    List<PaymentEntity> findByBillerIdAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            UUID billerId, OffsetDateTime start, OffsetDateTime end);

    List<PaymentEntity> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            OffsetDateTime start, OffsetDateTime end);

    List<PaymentEntity> findByStateAndNextRetryAtLessThanEqualOrderByNextRetryAt(
            PaymentStatus state, OffsetDateTime now, Pageable pageable);

    long countByCustomerIdAndCreatedAtAfter(UUID customerId, OffsetDateTime since);

    @Query(
            "select sum(p.totalAmount) from PaymentEntity p"
                    + " where p.customerId = :customerId and p.createdAt >= :since"
                    + " and p.state not in (com.paylink.payment.domain.PaymentStatus.REJECTED,"
                    + " com.paylink.payment.domain.PaymentStatus.REFUNDED)")
    BigDecimal sumCommittedSince(
            @Param("customerId") UUID customerId, @Param("since") OffsetDateTime since);

    @Query(
            "select sum(p.totalAmount) from PaymentEntity p"
                    + " where p.customerId = :customerId and p.createdAt >= :since"
                    + " and p.id <> :excludeId"
                    + " and p.state not in (com.paylink.payment.domain.PaymentStatus.REJECTED,"
                    + " com.paylink.payment.domain.PaymentStatus.REFUNDED)")
    BigDecimal sumCommittedSinceExcluding(
            @Param("customerId") UUID customerId,
            @Param("since") OffsetDateTime since,
            @Param("excludeId") UUID excludeId);
}
