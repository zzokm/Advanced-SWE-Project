package com.paylink.accounts.persistence;

import com.paylink.accounts.domain.Bucket;
import com.paylink.accounts.domain.EntryType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntryEntity, UUID> {

    java.util.List<LedgerEntryEntity> findByPaymentIdOrderByCreatedAtAsc(UUID paymentId);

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

    /**
     * Customer-facing history: one line per business event. A hold or release writes two lines
     * (available and held), so only the AVAILABLE line is shown, plus the final charge.
     */
    @Query(
            "select e from LedgerEntryEntity e where e.walletId = :walletId"
                    + " and (e.bucket = com.paylink.accounts.domain.Bucket.AVAILABLE"
                    + " or e.entryType = com.paylink.accounts.domain.EntryType.HOLD_CAPTURED)"
                    + " order by e.createdAt desc, e.id desc")
    Page<LedgerEntryEntity> findHistory(@Param("walletId") UUID walletId, Pageable pageable);

    List<LedgerEntryEntity> findByPaymentIdOrderByCreatedAtAscIdAsc(UUID paymentId);

    List<LedgerEntryEntity> findByEntryTypeAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            EntryType entryType, Instant start, Instant end);
}
