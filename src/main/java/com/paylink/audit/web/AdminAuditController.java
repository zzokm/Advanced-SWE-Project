package com.paylink.audit.web;

import com.paylink.audit.api.AuditRecordView;
import com.paylink.audit.service.AuditSearchService;
import com.paylink.config.RequiresRole;
import com.paylink.config.Role;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Admin audit log search (FR-25). Admin only (ADR-005). */
@RestController
@RequestMapping("/api/v1/admin/audit")
@RequiresRole(Role.ADMIN)
@Tag(name = "Admin", description = "Runtime configuration and reports. Admin only.")
public class AdminAuditController {

    private final AuditSearchService search;

    public AdminAuditController(AuditSearchService search) {
        this.search = search;
    }

    @Operation(
            summary = "Search audit log",
            description =
                    "Returns audit records ordered chronologically, optionally filtered by"
                            + " entityId, entityType, actorId, and ISO-8601 from/to timestamps.")
    @GetMapping
    public List<AuditRecordView> searchAudit(
            @RequestParam(required = false) UUID entityId,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String actorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    Instant to) {
        return search.search(entityId, entityType, actorId, from, to);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleInvalidFilter(IllegalArgumentException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }
}
