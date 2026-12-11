package com.paylink.accounts.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HoldRepository extends JpaRepository<HoldEntity, UUID> {

    Optional<HoldEntity> findByPaymentId(UUID paymentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from HoldEntity h where h.paymentId = :paymentId")
    Optional<HoldEntity> findByPaymentIdForUpdate(@Param("paymentId") UUID paymentId);
}
