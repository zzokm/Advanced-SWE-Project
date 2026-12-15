package com.paylink.reconciliation.service;

import com.paylink.reconciliation.persistence.ReconciliationItemEntity;
import java.math.BigDecimal;
import java.util.UUID;

/** One difference of a report. Amounts are decimal strings, like everywhere in the API. */
public record ReportItemView(
        String paymentReference,
        UUID paymentId,
        String outcome,
        String expectedAmount,
        String listedAmount,
        String detail) {

    static ReportItemView of(ReconciliationItemEntity item) {
        return new ReportItemView(
                item.getPaymentReference(),
                item.getPaymentId(),
                item.getOutcome().name(),
                text(item.getExpectedAmount()),
                text(item.getListedAmount()),
                item.getDetail());
    }

    private static String text(BigDecimal amount) {
        return amount == null ? null : amount.toPlainString();
    }
}
