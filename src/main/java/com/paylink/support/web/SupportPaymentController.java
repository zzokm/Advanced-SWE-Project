package com.paylink.support.web;

import com.paylink.config.RequiresRole;
import com.paylink.config.Role;
import com.paylink.support.service.PaymentHistoryService;
import com.paylink.support.service.PaymentHistoryView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Payment search for support (FR-20). Read-only. Support and admin only (ADR-005). */
@RestController
@RequestMapping("/api/v1/support")
@RequiresRole({Role.SUPPORT, Role.ADMIN})
@Tag(name = "Support", description = "Payment search and account blocking. Support and admin only.")
public class SupportPaymentController {

    private final PaymentHistoryService history;

    public SupportPaymentController(PaymentHistoryService history) {
        this.history = history;
    }

    @Operation(
            summary = "Find a payment by reference and see its history",
            description =
                    "Returns the payment with its ledger entries, notifications, reconciliation"
                            + " differences and audit records. Nothing can be changed from this view."
                            + " Returns 404 when no payment has that reference.")
    @GetMapping("/payments/{reference}")
    public PaymentHistoryView payment(@PathVariable String reference) {
        return history.byReference(reference);
    }
}
