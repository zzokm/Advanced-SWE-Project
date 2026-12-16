package com.paylink.support.adapter;

import com.paylink.accounts.domain.EntryType;
import com.paylink.accounts.persistence.LedgerEntryEntity;
import com.paylink.accounts.persistence.LedgerEntryRepository;
import com.paylink.biller.catalog.BillerCatalogService;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.persistence.PaymentEntity;
import com.paylink.payment.persistence.PaymentJpaRepository;
import com.paylink.support.port.DailyTotals;
import com.paylink.support.port.DailyTotals.BillerFailures;
import com.paylink.support.port.DailyTotalsPort;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Aggregates FR-28 daily totals from persisted payments and ledger entries (Africa/Cairo day). */
@Component
public class JpaDailyTotalsAdapter implements DailyTotalsPort {

    private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

    private final PaymentJpaRepository payments;
    private final LedgerEntryRepository ledgerEntries;
    private final BillerCatalogService billerCatalog;

    public JpaDailyTotalsAdapter(
            PaymentJpaRepository payments,
            LedgerEntryRepository ledgerEntries,
            BillerCatalogService billerCatalog) {
        this.payments = payments;
        this.ledgerEntries = ledgerEntries;
        this.billerCatalog = billerCatalog;
    }

    @Override
    public DailyTotals totalsFor(LocalDate day) {
        OffsetDateTime start = day.atStartOfDay(CAIRO).toOffsetDateTime();
        OffsetDateTime end = day.plusDays(1).atStartOfDay(CAIRO).toOffsetDateTime();
        List<PaymentEntity> dayPayments =
                payments.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(start, end);

        int completedCount = 0;
        BigDecimal completedAmount = BigDecimal.ZERO;
        BigDecimal feesEarned = BigDecimal.ZERO;
        Map<UUID, Integer> failuresByBillerId = new HashMap<>();

        for (PaymentEntity p : dayPayments) {
            if (p.getState() == PaymentStatus.COMPLETED) {
                completedCount++;
                completedAmount = completedAmount.add(p.getBillAmount());
                feesEarned = feesEarned.add(p.getFeeAmount());
            } else if (p.getState() == PaymentStatus.FAILED || p.getState() == PaymentStatus.REJECTED) {
                failuresByBillerId.merge(p.getBillerId(), 1, Integer::sum);
            }
        }

        Instant startInstant = start.toInstant();
        Instant endInstant = end.toInstant();
        BigDecimal commissionsPaid =
                ledgerEntries
                        .findByEntryTypeAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                                EntryType.COMMISSION_CREDIT, startInstant, endInstant)
                        .stream()
                        .map(LedgerEntryEntity::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<BillerFailures> failuresPerBiller =
                failuresByBillerId.entrySet().stream()
                        .map(
                                entry ->
                                        new BillerFailures(
                                                billerCatalog
                                                        .findCodeById(entry.getKey())
                                                        .orElse(entry.getKey().toString()),
                                                entry.getValue()))
                        .sorted(Comparator.comparing(BillerFailures::billerCode))
                        .toList();

        return new DailyTotals(
                day,
                completedCount,
                formatMoney(completedAmount),
                formatMoney(feesEarned),
                formatMoney(commissionsPaid),
                failuresPerBiller);
    }

    private static String formatMoney(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
