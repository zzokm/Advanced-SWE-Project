package com.paylink.support.service;

import com.paylink.audit.api.AuditHistoryPort;
import com.paylink.notifications.api.NotificationHistoryPort;
import com.paylink.reconciliation.service.ReconciliationFindingsService;
import com.paylink.support.domain.PaymentNotFoundException;
import com.paylink.support.port.BillerCallLookupPort;
import com.paylink.support.port.LedgerLookupPort;
import com.paylink.support.port.PaymentDetail;
import com.paylink.support.port.PaymentSearchPort;
import com.paylink.support.port.PaymentTransitionLookupPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Finds a payment by reference and gathers its state transitions, biller calls, ledger entries,
 * notifications, reconciliation differences and audit records (FR-20). Nothing here changes data.
 */
@Service
public class PaymentHistoryService {

    private final PaymentSearchPort payments;
    private final PaymentTransitionLookupPort transitions;
    private final BillerCallLookupPort billerCalls;
    private final LedgerLookupPort ledger;
    private final NotificationHistoryPort notifications;
    private final ReconciliationFindingsService reconciliation;
    private final AuditHistoryPort audit;

    public PaymentHistoryService(
            PaymentSearchPort payments,
            PaymentTransitionLookupPort transitions,
            BillerCallLookupPort billerCalls,
            LedgerLookupPort ledger,
            NotificationHistoryPort notifications,
            ReconciliationFindingsService reconciliation,
            AuditHistoryPort audit) {
        this.payments = payments;
        this.transitions = transitions;
        this.billerCalls = billerCalls;
        this.ledger = ledger;
        this.notifications = notifications;
        this.reconciliation = reconciliation;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PaymentHistoryView byReference(String reference) {
        String trimmed = reference == null ? "" : reference.trim();
        PaymentDetail payment =
                payments.findByReference(trimmed)
                        .orElseThrow(() -> new PaymentNotFoundException(trimmed));
        return new PaymentHistoryView(
                payment,
                transitions.transitionsFor(payment.paymentId()),
                billerCalls.callsFor(payment.paymentId()),
                ledger.entriesForPayment(payment.paymentId()),
                notifications.historyOf(payment.paymentId()),
                reconciliation.findingsFor(trimmed),
                audit.historyOf(payment.paymentId()));
    }
}
