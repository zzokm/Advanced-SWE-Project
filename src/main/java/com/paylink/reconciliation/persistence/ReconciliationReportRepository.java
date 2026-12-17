package com.paylink.reconciliation.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationReportRepository
        extends JpaRepository<ReconciliationReportEntity, UUID> {

    Optional<ReconciliationReportEntity> findBySettlementFileId(UUID settlementFileId);
}
