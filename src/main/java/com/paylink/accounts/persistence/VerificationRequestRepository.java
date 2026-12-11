package com.paylink.accounts.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VerificationRequestRepository
        extends JpaRepository<VerificationRequestEntity, UUID> {

    Optional<VerificationRequestEntity> findFirstByCustomerIdAndStatus(
            UUID customerId, String status);
}
