package com.paylink.reconciliation.service;

import com.paylink.reconciliation.domain.ReportNotFoundException;
import com.paylink.reconciliation.domain.SettlementFileNotFoundException;
import com.paylink.reconciliation.persistence.ReconciliationItemRepository;
import com.paylink.reconciliation.persistence.ReconciliationReportEntity;
import com.paylink.reconciliation.persistence.ReconciliationReportRepository;
import com.paylink.reconciliation.persistence.SettlementFileEntity;
import com.paylink.reconciliation.persistence.SettlementFileRepository;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Read side of Reconciliation: finds and shows reports by biller and date (FR-26, criterion 8). */
@Service
public class ReconciliationQueryService {

    private final SettlementFileRepository files;
    private final ReconciliationReportRepository reports;
    private final ReconciliationItemRepository items;

    public ReconciliationQueryService(
            SettlementFileRepository files,
            ReconciliationReportRepository reports,
            ReconciliationItemRepository items) {
        this.files = files;
        this.reports = reports;
        this.items = items;
    }

    /** Reports of a biller and/or day. A null filter matches everything. Newest day first. */
    public List<ReportSummaryView> find(String billerCode, LocalDate settlementDate) {
        return files.findAll().stream()
                .filter(file -> billerCode == null || file.getBillerCode().equals(billerCode))
                .filter(
                        file ->
                                settlementDate == null
                                        || file.getSettlementDate().equals(settlementDate))
                .flatMap(
                        file ->
                                reports.findBySettlementFileId(file.getId())
                                        .map(report -> summaryOf(report, file))
                                        .stream())
                .sorted(
                        Comparator.comparing(ReportSummaryView::settlementDate)
                                .reversed()
                                .thenComparing(ReportSummaryView::billerCode))
                .toList();
    }

    public ReportDetailView get(UUID reportId) {
        ReconciliationReportEntity report =
                reports.findById(reportId).orElseThrow(() -> new ReportNotFoundException(reportId));
        SettlementFileEntity file =
                files.findById(report.getSettlementFileId())
                        .orElseThrow(
                                () -> new SettlementFileNotFoundException(report.getSettlementFileId()));
        List<ReportItemView> differences =
                items.findByReportIdOrderByCreatedAt(report.getId()).stream()
                        .map(ReportItemView::of)
                        .toList();
        return new ReportDetailView(summaryOf(report, file), differences);
    }

    public Optional<UUID> reportIdFor(UUID settlementFileId) {
        return reports.findBySettlementFileId(settlementFileId)
                .map(ReconciliationReportEntity::getId);
    }

    private static ReportSummaryView summaryOf(
            ReconciliationReportEntity report, SettlementFileEntity file) {
        return new ReportSummaryView(
                report.getId(),
                file.getId(),
                file.getBillerCode(),
                file.getSettlementDate(),
                report.getMatchedCount(),
                report.getDifferenceCount(),
                report.getCreatedAt());
    }
}
