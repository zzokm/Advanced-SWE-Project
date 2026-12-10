package com.paylink.accounts.persistence;

import com.paylink.accounts.domain.Bucket;
import com.paylink.accounts.domain.EntryType;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntryEntity, UUID> {

    boolean existsByWalletIdAndCorrelationIdAndEntryType(
            UUID walletId, String correlationId, EntryType entryType);

    Optional<LedgerEntryEntity> findFirstByWalletIdAndCorrelationIdAndEntryType(
            UUID walletId, String correlationId, EntryType entryType);

    /** Sum of CREDIT minus DEBIT for one bucket. Returns null when there are no lines. */
    @Query(
            "select sum(case when e.direction = com.paylink.accounts.domain.Direction.CREDIT"
                    + " then e.amount else -e.amount end)"
                    + " from LedgerEntryEntity e"
                    + " where e.walletId = :walletId and e.bucket = :bucket")
    BigDecimal sumBucket(@Param("walletId") UUID walletId, @Param("bucket") Bucket bucket);
}
