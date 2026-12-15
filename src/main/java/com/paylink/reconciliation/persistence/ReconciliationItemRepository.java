package com.paylink.reconciliation.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationItemRepository
        extends JpaRepository<ReconciliationItemEntity, UUID> {

    List<ReconciliationItemEntity> findByReportIdOrderByCreatedAt(UUID reportId);
}
