package com.paylink.accounts.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VerificationRequestRepository
        extends JpaRepository<VerificationRequestEntity, UUID> {

    org.springframework.data.domain.Slice<VerificationRequestEntity> findByStatusOrderByCreatedAtAscIdAsc(
            String status, org.springframework.data.domain.Pageable pageable);

    Optional<VerificationRequestEntity> findFirstByCustomerIdAndStatus(
            UUID customerId, String status);

    Optional<VerificationRequestEntity> findFirstByCustomerIdOrderByCreatedAtDescIdDesc(
            UUID customerId);
}
