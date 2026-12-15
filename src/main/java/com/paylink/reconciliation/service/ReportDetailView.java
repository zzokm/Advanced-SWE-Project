package com.paylink.reconciliation.service;

import java.util.List;

/** A report with every difference found. */
public record ReportDetailView(ReportSummaryView summary, List<ReportItemView> items) {}
