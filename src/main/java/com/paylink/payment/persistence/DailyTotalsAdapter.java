package com.paylink.payment.persistence;

import com.paylink.biller.catalog.BillerCatalogService;
import com.paylink.support.port.DailyTotals;
import com.paylink.support.port.DailyTotalsPort;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * FR-28: payments and ledger totals for one Africa/Cairo calendar day. Amounts come from stored
 * payments and ledger rows, never from a rate in configuration.
 */
@Component
@Primary
public class DailyTotalsAdapter implements DailyTotalsPort {

    private final JdbcTemplate jdbc;
    private final BillerCatalogService billers;

    public DailyTotalsAdapter(JdbcTemplate jdbc, BillerCatalogService billers) {
        this.jdbc = jdbc;
        this.billers = billers;
    }

    @Override
    @Transactional(readOnly = true)
    public DailyTotals totalsFor(LocalDate day) {
        OffsetDateTime[] bounds = PaymentQueryAdapter.dayBounds(day);
        String completedSql =
                "select count(*), coalesce(sum(p.total_amount), 0), coalesce(sum(p.fee_amount), 0)"
                        + " from payments p where p.state = 'COMPLETED'"
                        + " and p.created_at >= ? and p.created_at < ?";
        Object[] completedRow =
                jdbc.queryForObject(
                        completedSql,
                        (rs, rowNum) ->
                                new Object[] {
                                    rs.getInt(1), rs.getBigDecimal(2), rs.getBigDecimal(3)
                                },
                        bounds[0],
                        bounds[1]);

        BigDecimal fees = sumCapturedFees(bounds);
        BigDecimal commissions = sumLedger("COMMISSION_CREDIT", bounds);

        return new DailyTotals(
                day,
                (Integer) completedRow[0],
                PaymentQueryAdapter.money((BigDecimal) completedRow[1]),
                PaymentQueryAdapter.money(fees),
                PaymentQueryAdapter.money(commissions),
                failedPerBiller(bounds));
    }

    private List<DailyTotals.BillerFailures> failedPerBiller(OffsetDateTime[] bounds) {
        List<BillerCount> counts =
                jdbc.query(
                        "select p.biller_id, count(*) as failed_count from payments p"
                                + " where p.state in ('FAILED', 'REFUNDED')"
                                + " and p.created_at >= ? and p.created_at < ?"
                                + " group by p.biller_id",
                        (rs, rowNum) ->
                                new BillerCount(
                                        rs.getObject("biller_id", UUID.class), rs.getInt("failed_count")),
                        bounds[0],
                        bounds[1]);
        return counts.stream()
                .map(
                        count ->
                                new DailyTotals.BillerFailures(
                                        billers.findCodeById(count.billerId()).orElse(count.billerId().toString()),
                                        count.failedCount()))
                .sorted(Comparator.comparing(DailyTotals.BillerFailures::billerCode))
                .toList();
    }

    private BigDecimal sumCapturedFees(OffsetDateTime[] bounds) {
        // Each captured hold ledger entry equals bill + fee; subtracting the payment's bill amount
        // keeps the fee total derived from the ledger even across midnight captures.
        return PaymentQueryAdapter.decimal(
                jdbc.queryForObject(
                        "select coalesce(sum(l.amount - p.bill_amount), 0)"
                                + " from ledger_entries l"
                                + " join payments p on p.id = l.payment_id"
                                + " where l.entry_type = 'HOLD_CAPTURED'"
                                + " and p.state = 'COMPLETED'"
                                + " and l.created_at >= ? and l.created_at < ?",
                        BigDecimal.class,
                        bounds[0],
                        bounds[1]));
    }

    private BigDecimal sumLedger(String entryType, OffsetDateTime[] bounds) {
        return PaymentQueryAdapter.decimal(
                jdbc.queryForObject(
                        "select coalesce(sum(l.amount), 0) from ledger_entries l"
                                + " where l.entry_type = ?"
                                + " and l.created_at >= ? and l.created_at < ?",
                        BigDecimal.class,
                        entryType,
                        bounds[0],
                        bounds[1]));
    }

    private record BillerCount(UUID billerId, int failedCount) {}
}
