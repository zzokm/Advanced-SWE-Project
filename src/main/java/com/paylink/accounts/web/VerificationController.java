package com.paylink.accounts.web;

import com.paylink.accounts.service.VerificationService;
import com.paylink.accounts.service.VerificationView;
import com.paylink.config.Actor;
import com.paylink.config.ActorContext;
import com.paylink.config.RequiresRole;
import com.paylink.config.Role;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class VerificationController {

    private final VerificationService verification;

    public VerificationController(VerificationService verification) {
        this.verification = verification;
    }

    @org.springframework.web.bind.annotation.GetMapping(
            "/customers/{customerId}/verification-requests/latest")
    public VerificationService.LatestStatus latest(@PathVariable UUID customerId) {
        return verification.latestForCustomer(customerId);
    }

    @PostMapping("/customers/{customerId}/verification-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public VerificationResponse submit(
            @PathVariable UUID customerId, @Valid @RequestBody SubmitVerificationRequest request) {
        return toResponse(verification.submit(customerId, request.documentRef()));
    }

    /** Admin approval (ADR-005). Uses validated ActorContext identity. */
    @RequiresRole(Role.ADMIN)
    @Operation(tags = "Admin", summary = "Approve customer verification")
    @PostMapping("/admin/verification-requests/{requestId}/approve")
    public VerificationResponse approve(
            @PathVariable UUID requestId,
            @RequestHeader(value = "X-Admin-Id", required = false) String adminId) {
        Actor actor = requireConsistentAdmin(adminId);
        return toResponse(verification.approve(requestId, actor.id()));
    }

    /** Admin rejection (ADR-005). Uses validated ActorContext identity. */
    @RequiresRole(Role.ADMIN)
    @Operation(tags = "Admin", summary = "Reject customer verification")
    @PostMapping("/admin/verification-requests/{requestId}/reject")
    public VerificationResponse reject(
            @PathVariable UUID requestId,
            @RequestHeader(value = "X-Admin-Id", required = false) String adminId,
            @Valid @RequestBody RejectVerificationRequest request) {
        Actor actor = requireConsistentAdmin(adminId);
        return toResponse(verification.reject(requestId, actor.id(), request.reason()));
    }

    public record Queue(java.util.List<VerificationService.Pending> items, boolean hasMore) {}

    @RequiresRole({Role.SUPPORT, Role.ADMIN})
    @org.springframework.web.bind.annotation.GetMapping("/support/verifications")
    public Queue pending(@org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int page) {
        var slice = verification.pending(page);
        return new Queue(slice.getContent(), slice.hasNext());
    }

    @RequiresRole({Role.SUPPORT, Role.ADMIN})
    @PostMapping("/support/verifications/{requestId}/approve")
    public VerificationResponse supportApprove(@PathVariable UUID requestId) {
        return approve(requestId, null);
    }

    @RequiresRole({Role.SUPPORT, Role.ADMIN})
    @PostMapping("/support/verifications/{requestId}/reject")
    public VerificationResponse supportReject(@PathVariable UUID requestId, @Valid @RequestBody RejectVerificationRequest request) {
        return reject(requestId, null, request);
    }

    private static Actor requireConsistentAdmin(String adminId) {
        Actor actor =
                ActorContext.current()
                        .orElseThrow(() -> new IllegalStateException("Missing actor context"));
        if (adminId != null && !adminId.isBlank() && !adminId.trim().equals(actor.id())) {
            throw new IllegalArgumentException("X-Admin-Id does not match X-Actor-Id");
        }
        return actor;
    }

    private VerificationResponse toResponse(VerificationView view) {
        return new VerificationResponse(view.requestId(), view.customerId(), view.status());
    }
}
