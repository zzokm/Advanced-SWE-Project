package com.paylink.support.refund;

import com.paylink.config.RequiresRole;
import com.paylink.config.Role;
import com.paylink.notifications.inbox.WorkspaceSessions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
public class RefundController {
    private final RefundWorkflow workflow;
    private final WorkspaceSessions sessions;
    public RefundController(RefundWorkflow workflow, WorkspaceSessions sessions) {
        this.workflow = workflow; this.sessions = sessions;
    }
    public record Reason(@NotBlank @Size(max = 500) String reason) {}
    public record View(UUID id, UUID paymentId, String paymentReference, String reference, java.math.BigDecimal amount, String status,
            String reason, java.time.Instant createdAt, java.time.Instant decidedAt, String decisionReason) {}
    public record PageView(java.util.List<View> items, boolean hasMore) {}
    private static View view(CompletedPaymentRefund r) {
        return r == null ? null : new View(r.getId(), r.getPaymentId(), r.getPaymentReference(), "REF-" + r.getId(), r.getAmount(),
                r.getStatus().name(), r.getReason(), r.getCreatedAt(), r.getDecidedAt(), r.getDecisionReason());
    }
    @PostMapping("/api/v1/workspace/refunds/{paymentId}")
    public View request(@RequestHeader(value="Authorization", required=false) String auth,
            @PathVariable UUID paymentId, @Valid @RequestBody Reason reason) {
        return view(workflow.request(sessions.customer(auth), paymentId, reason.reason().trim()));
    }
    public record StatusView(View refund) {}
    @GetMapping("/api/v1/workspace/refunds/{paymentId}")
    public StatusView status(@RequestHeader(value="Authorization", required=false) String auth, @PathVariable UUID paymentId) {
        return new StatusView(view(workflow.customerStatus(sessions.customer(auth), paymentId)));
    }
    @GetMapping("/api/v1/workspace/refunds")
    public PageView customerList(@RequestHeader(value="Authorization", required=false) String auth,
            @RequestParam(defaultValue="0") int page) {
        var result = workflow.customerList(sessions.customer(auth), page);
        return new PageView(result.stream().map(RefundController::view).toList(), result.hasNext());
    }
    private UUID previewCustomer(String auth) {
        UUID customer = sessions.customer(auth);
        if (!customer.equals(com.paylink.preview.PreviewSeedService.PREVIEW_CUSTOMER_ID))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
        return customer;
    }
    @GetMapping("/api/v1/workspace/preview-refunds")
    public PageView previewList(@RequestHeader(value="Authorization", required=false) String auth,
            @RequestParam(defaultValue="0") int page) {
        var result = workflow.customerList(previewCustomer(auth), page);
        return new PageView(result.stream().map(RefundController::view).toList(), result.hasNext());
    }
    @PostMapping("/api/v1/workspace/preview-refunds/{id}/{decision}")
    public View previewDecision(@RequestHeader(value="Authorization", required=false) String auth,
            @PathVariable UUID id, @PathVariable String decision, @Valid @RequestBody Reason reason) {
        if (!java.util.Set.of("approve", "reject").contains(decision))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);
        return view(workflow.decidePreview(previewCustomer(auth), id, decision.equals("approve"), reason.reason().trim()));
    }
    @RequiresRole({Role.SUPPORT, Role.ADMIN})
    @GetMapping("/api/v1/support/refunds")
    public PageView pending(@RequestParam(defaultValue="0") int page) {
        var result = workflow.list(page);
        return new PageView(result.stream().map(RefundController::view).toList(), result.hasNext());
    }
    @RequiresRole({Role.SUPPORT, Role.ADMIN})
    @PostMapping("/api/v1/support/refunds/{id}/approve")
    public View approve(@PathVariable UUID id, @Valid @RequestBody Reason reason) {
        return view(workflow.decide(id, true, reason.reason().trim()));
    }
    @RequiresRole({Role.SUPPORT, Role.ADMIN})
    @PostMapping("/api/v1/support/refunds/{id}/reject")
    public View reject(@PathVariable UUID id, @Valid @RequestBody Reason reason) {
        return view(workflow.decide(id, false, reason.reason().trim()));
    }
}
