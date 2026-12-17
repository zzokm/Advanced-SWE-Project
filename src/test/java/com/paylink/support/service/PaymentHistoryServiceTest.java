package com.paylink.support.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.paylink.audit.api.AuditEntry;
import com.paylink.audit.api.AuditPort;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.persistence.NotificationMessageEntity;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.BillerCallRecorder;
import com.paylink.payment.port.BillerCallRecorder.BillerCall;
import com.paylink.payment.port.PaymentTransitionRecorder;
import com.paylink.reconciliation.domain.ReconciliationOutcome;
import com.paylink.reconciliation.persistence.ReconciliationFindingRepository;
import com.paylink.reconciliation.persistence.ReconciliationItemEntity;
import com.paylink.support.domain.PaymentNotFoundException;
import com.paylink.support.port.LedgerLine;
import com.paylink.support.port.LedgerLookupPort;
import com.paylink.support.port.PaymentDetail;
import com.paylink.support.port.PaymentSearchPort;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

/** FR-20: a payment found by reference with everything related to it, and nothing else. */
@SpringBootTest
class PaymentHistoryServiceTest {

    @Autowired PaymentHistoryService history;
    @Autowired NotificationMessageRepository notificationMessages;
    @Autowired ReconciliationFindingRepository findings;
    @Autowired AuditPort audit;
    @Autowired PaymentTransitionRecorder transitions;
    @Autowired BillerCallRecorder billerCalls;
    @MockBean PaymentSearchPort payments;
    @MockBean LedgerLookupPort ledger;

    private static PaymentDetail detail(UUID paymentId, String reference) {
        return new PaymentDetail(
                paymentId,
                reference,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "350.00",
                "2.50",
                "352.50",
                "FAILED",
                "BILLER_REFUSED",
                "refused",
                2,
                OffsetDateTime.parse("2026-12-14T10:00:00Z"),
                OffsetDateTime.parse("2026-12-14T10:05:00Z"));
    }

    @Test
    @DisplayName("The history joins the payment, ledger, notifications, reconciliation and audit")
    void historyCombinesEverySource() {
        UUID paymentId = UUID.randomUUID();
        String reference = "PAY-H-" + UUID.randomUUID();
        when(payments.findByReference(reference)).thenReturn(Optional.of(detail(paymentId, reference)));
        when(ledger.entriesForPayment(paymentId))
                .thenReturn(
                        List.of(
                                new LedgerLine(
                                        Instant.parse("2026-12-14T10:00:01Z"),
                                        "HOLD",
                                        "DEBIT",
                                        "AVAILABLE",
                                        "352.50",
                                        "payment hold")));
        notificationMessages.save(
                new NotificationMessageEntity(
                        UUID.randomUUID(),
                        "payment.failed",
                        paymentId,
                        UUID.randomUUID(),
                        NotificationChannel.SMS,
                        "payment-failed-sms",
                        "+200000000000",
                        "text"));
        findings.save(
                new ReconciliationItemEntity(
                        UUID.randomUUID(),
                        reference,
                        paymentId,
                        ReconciliationOutcome.FAILED_BUT_LISTED,
                        new BigDecimal("350.00"),
                        new BigDecimal("350.00"),
                        "flagged"));
        audit.record(AuditEntry.bySystem("PAYMENT_RECONCILED_FAILED", "PAYMENT", paymentId, "settlement"));
        transitions.record(
                paymentId,
                PaymentStatus.INITIATED,
                PaymentStatus.FUNDS_HELD,
                "Funds held",
                OffsetDateTime.parse("2026-12-14T10:00:01Z"));
        billerCalls.record(
                new BillerCall(
                        paymentId,
                        reference,
                        "SUBMIT",
                        "REFUSED",
                        "BILLER_REFUSED",
                        null,
                        new BigDecimal("350.00"),
                        120,
                        OffsetDateTime.parse("2026-12-14T10:00:02Z")));

        PaymentHistoryView view = history.byReference(reference);

        assertThat(view.payment().reference()).isEqualTo(reference);
        assertThat(view.payment().state()).isEqualTo("FAILED");
        assertThat(view.payment().failureCode()).isEqualTo("BILLER_REFUSED");
        assertThat(view.transitions()).hasSize(1);
        assertThat(view.transitions().get(0).toState()).isEqualTo("FUNDS_HELD");
        assertThat(view.billerCalls()).hasSize(1);
        assertThat(view.billerCalls().get(0).failureCode()).isEqualTo("BILLER_REFUSED");
        assertThat(view.ledger()).hasSize(1);
        assertThat(view.notifications()).hasSize(1);
        assertThat(view.notifications().get(0).channel()).isEqualTo("SMS");
        assertThat(view.notifications().get(0).status()).isEqualTo("PENDING");
        assertThat(view.reconciliation()).hasSize(1);
        assertThat(view.reconciliation().get(0).outcome()).isEqualTo("FAILED_BUT_LISTED");
        assertThat(view.audit()).hasSize(1);
        assertThat(view.audit().get(0).action()).isEqualTo("PAYMENT_RECONCILED_FAILED");
    }

    @Test
    @DisplayName("A payment with no related records still returns, with empty lists")
    void paymentWithoutRelatedRecords() {
        UUID paymentId = UUID.randomUUID();
        String reference = "PAY-H-" + UUID.randomUUID();
        when(payments.findByReference(reference)).thenReturn(Optional.of(detail(paymentId, reference)));

        PaymentHistoryView view = history.byReference(reference);

        assertThat(view.ledger()).isEmpty();
        assertThat(view.notifications()).isEmpty();
        assertThat(view.reconciliation()).isEmpty();
        assertThat(view.audit()).isEmpty();
    }

    @Test
    @DisplayName("An unknown reference is reported as not found")
    void unknownReferenceIsNotFound() {
        assertThatThrownBy(() -> history.byReference("PAY-NOPE"))
                .isInstanceOf(PaymentNotFoundException.class);
    }
}
