package com.paylink.reconciliation.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** JPA repository for reading and persisting discrepancy items of a reconciliation report. */
public interface ReconciliationItemRepository
        extends JpaRepository<ReconciliationItemEntity, UUID> {

    List<ReconciliationItemEntity> findByReportIdOrderByCreatedAt(UUID reportId);
}
