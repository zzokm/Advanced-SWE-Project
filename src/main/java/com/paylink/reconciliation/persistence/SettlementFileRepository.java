package com.paylink.reconciliation.persistence;

import com.paylink.reconciliation.domain.SettlementFileStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** JPA repository for stored biller settlement files and pending-file sweeps (FR-26). */
public interface SettlementFileRepository extends JpaRepository<SettlementFileEntity, UUID> {

    Optional<SettlementFileEntity> findByBillerCodeAndSettlementDate(
            String billerCode, LocalDate settlementDate);

    List<SettlementFileEntity> findByStatus(SettlementFileStatus status);
}
