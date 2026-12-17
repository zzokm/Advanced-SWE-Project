package com.paylink.reconciliation.web;

import com.paylink.config.RequiresRole;
import com.paylink.config.Role;
import com.paylink.reconciliation.domain.SettlementSource;
import com.paylink.reconciliation.service.ReconciliationQueryService;
import com.paylink.reconciliation.service.ReportDetailView;
import com.paylink.reconciliation.service.ReportSummaryView;
import com.paylink.reconciliation.service.SettlementImportResult;
import com.paylink.reconciliation.service.SettlementImportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Settlement import and discrepancy reports (FR-26). Support and admin only (ADR-005). */
@RestController
@RequestMapping("/api/v1/reconciliation")
@RequiresRole({Role.SUPPORT, Role.ADMIN})
@Tag(
        name = "Reconciliation",
        description = "Biller settlement files and discrepancy reports (FR-26). Support and admin only.")
public class ReconciliationController {

    private final SettlementImportService importer;
    private final ReconciliationQueryService queries;

    public ReconciliationController(
            SettlementImportService importer, ReconciliationQueryService queries) {
        this.importer = importer;
        this.queries = queries;
    }

    @Operation(
            summary = "Import a biller's settlement file",
            description =
                    "Validates and stores the CSV for one biller and day. The comparison runs when the"
                            + " settlement.received event is processed, so the report may appear a moment"
                            + " later. Importing the same biller and day again returns the same"
                            + " settlement. A malformed or empty file is rejected with 400.")
    @PostMapping(
            path = "/settlements/{billerCode}/{date}",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ImportResponse importSettlement(
            @PathVariable String billerCode,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam("file") MultipartFile file)
            throws IOException {
        String content = new String(file.getBytes(), StandardCharsets.UTF_8);
        SettlementImportResult result =
                importer.importFile(billerCode, date, content, SettlementSource.MANUAL_IMPORT);
        return new ImportResponse(
                result.settlementId(),
                result.billerCode(),
                result.settlementDate(),
                result.rowCount(),
                result.status().name(),
                queries.reportIdFor(result.settlementId()).orElse(null));
    }

    @Operation(
            summary = "Find reconciliation reports",
            description = "Filters by biller code and/or settlement day. Without filters, lists all reports.")
    @GetMapping("/reports")
    public List<ReportSummaryView> reports(
            @RequestParam(required = false) String billerCode,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate date) {
        return queries.find(billerCode, date);
    }

    @Operation(
            summary = "Read one reconciliation report",
            description = "Shows the matched count and every difference found, with both amounts.")
    @GetMapping("/reports/{reportId}")
    public ReportDetailView report(@PathVariable UUID reportId) {
        return queries.get(reportId);
    }
}
