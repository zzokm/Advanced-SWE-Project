package com.paylink.reconciliation.service;

import com.paylink.audit.api.AuditEntry;
import com.paylink.audit.api.AuditPort;
import com.paylink.reconciliation.domain.ReconciliationOutcome;
import com.paylink.reconciliation.domain.SettlementFileNotFoundException;
import com.paylink.reconciliation.domain.SettlementFileStatus;
import com.paylink.reconciliation.domain.SettlementRow;
import com.paylink.reconciliation.persistence.ReconciliationItemEntity;
import com.paylink.reconciliation.persistence.ReconciliationItemRepository;
import com.paylink.reconciliation.persistence.ReconciliationReportEntity;
import com.paylink.reconciliation.persistence.ReconciliationReportRepository;
import com.paylink.reconciliation.persistence.SettlementFileEntity;
import com.paylink.reconciliation.persistence.SettlementFileRepository;
import com.paylink.reconciliation.port.PaymentLookupPort;
import com.paylink.reconciliation.port.PaymentResolutionPort;
import com.paylink.reconciliation.port.PaymentSnapshot;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Compares a stored settlement file with PayLink's payments and writes the discrepancy report
 * (FR-26). The comparison, the resolution of Unknown payments, their audit records and the report
 * are one transaction, so a failure leaves nothing half done and the event is retried. A file that
 * already has a report is not compared again.
 *
 * <p>A payment PayLink has as failed but the biller received is reported and left unchanged for
 * support to review (hard case #7).
 */
@Service
public class ReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationService.class);

    private final SettlementFileRepository files;
    private final ReconciliationReportRepository reports;
    private final ReconciliationItemRepository items;
    private final SettlementCsvParser parser;
    private final PaymentLookupPort payments;
    private final PaymentResolutionPort resolution;
    private final AuditPort audit;
    private final TransactionTemplate transaction;

    public ReconciliationService(
            SettlementFileRepository files,
            ReconciliationReportRepository reports,
            ReconciliationItemRepository items,
            SettlementCsvParser parser,
            PaymentLookupPort payments,
            PaymentResolutionPort resolution,
            AuditPort audit,
            PlatformTransactionManager transactionManager) {
        this.files = files;
        this.reports = reports;
        this.items = items;
        this.parser = parser;
        this.payments = payments;
        this.resolution = resolution;
        this.audit = audit;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public ReconciliationReportEntity reconcile(UUID settlementFileId) {
        Optional<ReconciliationReportEntity> existing =
                reports.findBySettlementFileId(settlementFileId);
        if (existing.isPresent()) {
            return existing.get();
        }
        return transaction.execute(status -> compare(settlementFileId));
    }

    /** Compares every file that is still Received, for example when its event was lost. */
    public int reconcilePending() {
        int processed = 0;
        for (SettlementFileEntity file : files.findByStatus(SettlementFileStatus.RECEIVED)) {
            try {
                reconcile(file.getId());
                processed++;
            } catch (RuntimeException failure) {
                log.warn("Could not reconcile settlement file {}", file.getId(), failure);
            }
        }
        return processed;
    }

    private ReconciliationReportEntity compare(UUID settlementFileId) {
        SettlementFileEntity file =
                files.findById(settlementFileId)
                        .orElseThrow(() -> new SettlementFileNotFoundException(settlementFileId));
        List<SettlementRow> rows = parser.parse(file.getContent());

        List<Finding> findings = new ArrayList<>();
        Set<String> listed = new HashSet<>();
        int matched = 0;

        for (SettlementRow row : rows) {
            listed.add(row.paymentReference());
            Optional<PaymentSnapshot> payment = payments.findByReference(row.paymentReference());
            if (payment.isEmpty()) {
                findings.add(
                        new Finding(
                                ReconciliationOutcome.UNKNOWN_TO_PAYLINK,
                                row.paymentReference(),
                                null,
                                null,
                                row.amount(),
                                "Listed by the biller but not known to PayLink"));
                continue;
            }
            matched += compareListed(file, row, payment.get(), findings);
        }
        for (PaymentSnapshot payment :
                payments.findByBillerAndDay(file.getBillerCode(), file.getSettlementDate())) {
            if (!listed.contains(payment.paymentReference())) {
                compareMissing(file, payment, findings);
            }
        }

        ReconciliationReportEntity report =
                reports.save(new ReconciliationReportEntity(file.getId(), matched, findings.size()));
        items.saveAll(
                findings.stream()
                        .map(
                                finding ->
                                        new ReconciliationItemEntity(
                                                report.getId(),
                                                finding.reference(),
                                                finding.paymentId(),
                                                finding.outcome(),
                                                finding.expected(),
                                                finding.listed(),
                                                finding.detail()))
                        .toList());
        file.markProcessed();
        files.save(file);
        return report;
    }

    /** Returns 1 when the payment matches, otherwise records a finding and returns 0. */
    private int compareListed(
            SettlementFileEntity file,
            SettlementRow row,
            PaymentSnapshot payment,
            List<Finding> findings) {
        boolean sameAmount = payment.billAmount().compareTo(row.amount()) == 0;
        switch (payment.outcome()) {
            case COMPLETED -> {
                if (sameAmount) {
                    return 1;
                }
                findings.add(amountMismatch(row, payment));
            }
            case FAILED ->
                    findings.add(
                            new Finding(
                                    ReconciliationOutcome.FAILED_BUT_LISTED,
                                    row.paymentReference(),
                                    payment.paymentId(),
                                    payment.billAmount(),
                                    row.amount(),
                                    "PayLink has this payment as failed but the biller received it."
                                            + " Not changed automatically: support must review."));
            case UNKNOWN -> {
                if (!sameAmount) {
                    findings.add(amountMismatch(row, payment));
                } else {
                    resolution.confirmUnknownAsCompleted(
                            payment.paymentId(), row.billerReference());
                    recordResolution("PAYMENT_RECONCILED_COMPLETED", payment, file);
                    findings.add(
                            new Finding(
                                    ReconciliationOutcome.UNKNOWN_RESOLVED_COMPLETED,
                                    row.paymentReference(),
                                    payment.paymentId(),
                                    payment.billAmount(),
                                    row.amount(),
                                    "Unknown payment listed by the biller, now completed"));
                }
            }
            case IN_PROGRESS -> {
                // Not decided yet. A later settlement file will cover it.
            }
        }
        return 0;
    }

    private void compareMissing(
            SettlementFileEntity file, PaymentSnapshot payment, List<Finding> findings) {
        switch (payment.outcome()) {
            case COMPLETED ->
                    findings.add(
                            new Finding(
                                    ReconciliationOutcome.COMPLETED_NOT_LISTED,
                                    payment.paymentReference(),
                                    payment.paymentId(),
                                    payment.billAmount(),
                                    null,
                                    "PayLink completed this payment but the biller's file does not"
                                            + " list it"));
            case UNKNOWN -> {
                resolution.failUnknown(
                        payment.paymentId(), "Reconciliation: no payment at biller");
                recordResolution("PAYMENT_RECONCILED_FAILED", payment, file);
                findings.add(
                        new Finding(
                                ReconciliationOutcome.UNKNOWN_RESOLVED_FAILED,
                                payment.paymentReference(),
                                payment.paymentId(),
                                payment.billAmount(),
                                null,
                                "Unknown payment not listed by the biller, now failed"));
            }
            default -> {
                // Failed or in progress: nothing to report.
            }
        }
    }

    private static Finding amountMismatch(SettlementRow row, PaymentSnapshot payment) {
        return new Finding(
                ReconciliationOutcome.AMOUNT_MISMATCH,
                row.paymentReference(),
                payment.paymentId(),
                payment.billAmount(),
                row.amount(),
                "PayLink and the biller have different amounts for this payment");
    }

    private void recordResolution(String action, PaymentSnapshot payment, SettlementFileEntity file) {
        audit.record(
                AuditEntry.bySystem(
                        action,
                        "PAYMENT",
                        payment.paymentId(),
                        "Settlement " + file.getBillerCode() + " " + file.getSettlementDate()));
    }

    private record Finding(
            ReconciliationOutcome outcome,
            String reference,
            UUID paymentId,
            BigDecimal expected,
            BigDecimal listed,
            String detail) {}
}
