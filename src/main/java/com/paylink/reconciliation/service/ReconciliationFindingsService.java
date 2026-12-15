package com.paylink.reconciliation.service;

import com.paylink.reconciliation.persistence.ReconciliationFindingRepository;
import java.util.List;
import org.springframework.stereotype.Service;

/** Differences reconciliation flagged for a payment, shown next to its history. */
@Service
public class ReconciliationFindingsService {

    private final ReconciliationFindingRepository findings;

    public ReconciliationFindingsService(ReconciliationFindingRepository findings) {
        this.findings = findings;
    }

    public List<ReportItemView> findingsFor(String paymentReference) {
        return findings.findByPaymentReferenceOrderByCreatedAt(paymentReference).stream()
                .map(ReportItemView::of)
                .toList();
    }
}
