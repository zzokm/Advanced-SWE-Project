package com.paylink.support.web;

import com.paylink.config.RequiresRole;
import com.paylink.config.Role;
import com.paylink.support.port.DailyTotals;
import com.paylink.support.service.DailyTotalsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Daily totals for the admin (FR-28). Admin only (ADR-005). */
@RestController
@RequestMapping("/api/v1/admin/reports")
@RequiresRole(Role.ADMIN)
@Tag(name = "Admin", description = "Runtime configuration and reports. Admin only.")
public class AdminReportController {

    private final DailyTotalsService totals;

    public AdminReportController(DailyTotalsService totals) {
        this.totals = totals;
    }

    @Operation(
            summary = "Daily totals",
            description =
                    "Completed payments (count and amount), fees earned, commissions paid and failed"
                            + " payments per biller for one day. Without a date it shows today. A day with"
                            + " no payments shows zeros.")
    @GetMapping("/daily-totals")
    public DailyTotals dailyTotals(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate date) {
        return totals.totalsFor(date);
    }
}
