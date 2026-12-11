package com.paylink.accounts.web;

import com.paylink.accounts.service.VerificationService;
import com.paylink.accounts.service.VerificationView;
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

    @PostMapping("/customers/{customerId}/verification-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public VerificationResponse submit(
            @PathVariable UUID customerId, @Valid @RequestBody SubmitVerificationRequest request) {
        return toResponse(verification.submit(customerId, request.documentRef()));
    }

    /** The Admin is identified by a header until login exists. */
    @PostMapping("/admin/verification-requests/{requestId}/approve")
    public VerificationResponse approve(
            @PathVariable UUID requestId, @RequestHeader("X-Admin-Id") String adminId) {
        return toResponse(verification.approve(requestId, adminId));
    }

    @PostMapping("/admin/verification-requests/{requestId}/reject")
    public VerificationResponse reject(
            @PathVariable UUID requestId,
            @RequestHeader("X-Admin-Id") String adminId,
            @Valid @RequestBody RejectVerificationRequest request) {
        return toResponse(verification.reject(requestId, adminId, request.reason()));
    }

    private VerificationResponse toResponse(VerificationView view) {
        return new VerificationResponse(view.requestId(), view.customerId(), view.status());
    }
}
