package com.paylink.reconciliation.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Finds the differences reconciliation flagged for one payment reference (FR-20, criterion 5). */
public interface ReconciliationFindingRepository
        extends JpaRepository<ReconciliationItemEntity, UUID> {

    List<ReconciliationItemEntity> findByPaymentReferenceOrderByCreatedAt(String paymentReference);
}
