package com.paylink.support.service;

import com.paylink.audit.api.AuditView;
import com.paylink.notifications.api.NotificationView;
import com.paylink.reconciliation.service.ReportItemView;
import com.paylink.support.port.LedgerLine;
import com.paylink.support.port.PaymentDetail;
import java.util.List;

/** A payment with everything related to it. Read-only (FR-20, criterion 8). */
public record PaymentHistoryView(
        PaymentDetail payment,
        List<LedgerLine> ledger,
        List<NotificationView> notifications,
        List<ReportItemView> reconciliation,
        List<AuditView> audit) {}
