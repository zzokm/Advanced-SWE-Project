package com.paylink.support.port;

import java.time.LocalDate;
import java.util.List;

/**
 * Totals of one day (FR-28). Amounts are decimal strings in EGP with 2 places. Fees and commissions
 * must equal the sums of the matching ledger entries of that day.
 */
public record DailyTotals(
        LocalDate date,
        int completedCount,
        String completedAmount,
        String feesEarned,
        String commissionsPaid,
        List<BillerFailures> failuresPerBiller) {

    public record BillerFailures(String billerCode, int failedCount) {}
}
