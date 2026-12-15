package com.paylink.reconciliation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.paylink.audit.persistence.AuditLogEntity;
import com.paylink.audit.persistence.AuditLogRepository;
import com.paylink.reconciliation.domain.ReconciliationOutcome;
import com.paylink.reconciliation.domain.SettlementFileStatus;
import com.paylink.reconciliation.domain.SettlementSource;
import com.paylink.reconciliation.persistence.ReconciliationItemEntity;
import com.paylink.reconciliation.persistence.ReconciliationItemRepository;
import com.paylink.reconciliation.persistence.ReconciliationReportEntity;
import com.paylink.reconciliation.persistence.ReconciliationReportRepository;
import com.paylink.reconciliation.persistence.SettlementFileEntity;
import com.paylink.reconciliation.persistence.SettlementFileRepository;
import com.paylink.reconciliation.port.PaymentLookupPort;
import com.paylink.reconciliation.port.PaymentOutcome;
import com.paylink.reconciliation.port.PaymentResolutionPort;
import com.paylink.reconciliation.port.PaymentSnapshot;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

/** FR-26 and hard case #7: the comparison, the report and the resolution of Unknown payments. */
@SpringBootTest
class ReconciliationServiceTest {

    private static final LocalDate DAY = LocalDate.parse("2026-12-12");

    @Autowired ReconciliationService reconciliation;
    @Autowired SettlementFileRepository files;
    @Autowired ReconciliationReportRepository reports;
    @Autowired ReconciliationItemRepository items;
    @Autowired AuditLogRepository auditRows;
    @MockBean PaymentLookupPort payments;
    @MockBean PaymentResolutionPort resolution;

    private static String row(String reference, String amount) {
        return reference + ",ELEC-" + reference + "," + amount + ",2026-12-12T14:03:11+02:00";
    }

    private SettlementFileEntity fileWith(String... rows) {
        String content =
                "payment_reference,biller_reference,amount,paid_at\n" + String.join("\n", rows) + "\n";
        return files.save(
                new SettlementFileEntity(
                        "B-" + UUID.randomUUID(),
                        DAY,
                        SettlementSource.MANUAL_IMPORT,
                        rows.length,
                        content));
    }

    private static PaymentSnapshot payment(String reference, PaymentOutcome outcome, String amount) {
        return new PaymentSnapshot(UUID.randomUUID(), reference, outcome, new BigDecimal(amount));
    }

    private void paymentsKnown(PaymentSnapshot... known) {
        for (PaymentSnapshot snapshot : known) {
            when(payments.findByReference(snapshot.paymentReference()))
                    .thenReturn(Optional.of(snapshot));
        }
    }

    private List<ReconciliationItemEntity> itemsOf(ReconciliationReportEntity report) {
        return items.findByReportIdOrderByCreatedAt(report.getId());
    }

    @Test
    @DisplayName("A completed payment with the same amount is matched and not flagged")
    void matchedPaymentIsOnlyCounted() {
        SettlementFileEntity file = fileWith(row("PAY-1", "350.00"));
        paymentsKnown(payment("PAY-1", PaymentOutcome.COMPLETED, "350.00"));

        ReconciliationReportEntity report = reconciliation.reconcile(file.getId());

        assertThat(report.getMatchedCount()).isEqualTo(1);
        assertThat(report.getDifferenceCount()).isZero();
        assertThat(itemsOf(report)).isEmpty();
        assertThat(files.findById(file.getId()).orElseThrow().getStatus())
                .isEqualTo(SettlementFileStatus.PROCESSED);
    }

    @Test
    @DisplayName("Hard case #7: a failed payment that the biller received is flagged and not changed")
    void failedButListedIsFlaggedAndLeftUnchanged() {
        SettlementFileEntity file = fileWith(row("PAY-1", "350.00"));
        PaymentSnapshot failed = payment("PAY-1", PaymentOutcome.FAILED, "350.00");
        paymentsKnown(failed);

        ReconciliationReportEntity report = reconciliation.reconcile(file.getId());

        assertThat(report.getDifferenceCount()).isEqualTo(1);
        ReconciliationItemEntity item = itemsOf(report).get(0);
        assertThat(item.getOutcome()).isEqualTo(ReconciliationOutcome.FAILED_BUT_LISTED);
        assertThat(item.getPaymentReference()).isEqualTo("PAY-1");
        assertThat(item.getPaymentId()).isEqualTo(failed.paymentId());
        verifyNoInteractions(resolution);
    }

    @Test
    @DisplayName("A completed payment missing from the file is flagged")
    void completedButNotListedIsFlagged() {
        SettlementFileEntity file = fileWith(row("PAY-1", "350.00"));
        paymentsKnown(payment("PAY-1", PaymentOutcome.COMPLETED, "350.00"));
        PaymentSnapshot missing = payment("PAY-2", PaymentOutcome.COMPLETED, "10.50");
        when(payments.findByBillerAndDay(anyString(), eq(DAY))).thenReturn(List.of(missing));

        ReconciliationReportEntity report = reconciliation.reconcile(file.getId());

        assertThat(report.getMatchedCount()).isEqualTo(1);
        ReconciliationItemEntity item = itemsOf(report).get(0);
        assertThat(item.getOutcome()).isEqualTo(ReconciliationOutcome.COMPLETED_NOT_LISTED);
        assertThat(item.getPaymentReference()).isEqualTo("PAY-2");
    }

    @Test
    @DisplayName("Different amounts are flagged with both amounts")
    void amountMismatchShowsBothAmounts() {
        SettlementFileEntity file = fileWith(row("PAY-1", "340.00"));
        paymentsKnown(payment("PAY-1", PaymentOutcome.COMPLETED, "350.00"));

        ReconciliationItemEntity item = itemsOf(reconciliation.reconcile(file.getId())).get(0);

        assertThat(item.getOutcome()).isEqualTo(ReconciliationOutcome.AMOUNT_MISMATCH);
        assertThat(item.getExpectedAmount()).isEqualByComparingTo("350.00");
        assertThat(item.getListedAmount()).isEqualByComparingTo("340.00");
    }

    @Test
    @DisplayName("A reference PayLink does not know is flagged")
    void unknownToPayLinkIsFlagged() {
        SettlementFileEntity file = fileWith(row("PAY-X", "20.00"));

        ReconciliationItemEntity item = itemsOf(reconciliation.reconcile(file.getId())).get(0);

        assertThat(item.getOutcome()).isEqualTo(ReconciliationOutcome.UNKNOWN_TO_PAYLINK);
        assertThat(item.getPaymentId()).isNull();
        assertThat(item.getListedAmount()).isEqualByComparingTo("20.00");
    }

    @Test
    @DisplayName("An Unknown payment listed by the biller becomes Completed and is audited")
    void unknownListedBecomesCompleted() {
        SettlementFileEntity file = fileWith(row("PAY-1", "350.00"));
        PaymentSnapshot unknown = payment("PAY-1", PaymentOutcome.UNKNOWN, "350.00");
        paymentsKnown(unknown);

        ReconciliationReportEntity report = reconciliation.reconcile(file.getId());

        verify(resolution).confirmUnknownAsCompleted(unknown.paymentId(), "ELEC-PAY-1");
        assertThat(itemsOf(report).get(0).getOutcome())
                .isEqualTo(ReconciliationOutcome.UNKNOWN_RESOLVED_COMPLETED);
        AuditLogEntity audit = auditRows.findByEntityId(unknown.paymentId()).get(0);
        assertThat(audit.getAction()).isEqualTo("PAYMENT_RECONCILED_COMPLETED");
        assertThat(audit.getActorType()).isEqualTo("SYSTEM");
    }

    @Test
    @DisplayName("An Unknown payment missing from the file becomes Failed and is audited")
    void unknownNotListedBecomesFailed() {
        SettlementFileEntity file = fileWith(row("PAY-1", "350.00"));
        paymentsKnown(payment("PAY-1", PaymentOutcome.COMPLETED, "350.00"));
        PaymentSnapshot unknown = payment("PAY-2", PaymentOutcome.UNKNOWN, "10.50");
        when(payments.findByBillerAndDay(anyString(), eq(DAY))).thenReturn(List.of(unknown));

        ReconciliationReportEntity report = reconciliation.reconcile(file.getId());

        verify(resolution).failUnknown(unknown.paymentId(), "Reconciliation: no payment at biller");
        assertThat(itemsOf(report).get(0).getOutcome())
                .isEqualTo(ReconciliationOutcome.UNKNOWN_RESOLVED_FAILED);
        assertThat(auditRows.findByEntityId(unknown.paymentId()).get(0).getAction())
                .isEqualTo("PAYMENT_RECONCILED_FAILED");
    }

    @Test
    @DisplayName("Processing the same file again returns the same report and changes nothing twice")
    void sameFileTwiceGivesTheSameReport() {
        SettlementFileEntity file = fileWith(row("PAY-1", "350.00"));
        PaymentSnapshot unknown = payment("PAY-1", PaymentOutcome.UNKNOWN, "350.00");
        paymentsKnown(unknown);

        ReconciliationReportEntity first = reconciliation.reconcile(file.getId());
        ReconciliationReportEntity second = reconciliation.reconcile(file.getId());

        assertThat(second.getId()).isEqualTo(first.getId());
        verify(resolution, times(1)).confirmUnknownAsCompleted(unknown.paymentId(), "ELEC-PAY-1");
        assertThat(reports.findBySettlementFileId(file.getId())).isPresent();
    }

    @Test
    @DisplayName("A file whose event was lost is compared by the pending sweep")
    void pendingFilesAreSwept() {
        SettlementFileEntity file = fileWith(row("PAY-1", "350.00"));
        paymentsKnown(payment("PAY-1", PaymentOutcome.COMPLETED, "350.00"));

        reconciliation.reconcilePending();

        assertThat(reports.findBySettlementFileId(file.getId())).isPresent();
        assertThat(files.findById(file.getId()).orElseThrow().getStatus())
                .isEqualTo(SettlementFileStatus.PROCESSED);
    }
}
