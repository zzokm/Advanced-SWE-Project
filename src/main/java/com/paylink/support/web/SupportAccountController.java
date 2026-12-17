package com.paylink.support.web;

import com.paylink.config.RequiresRole;
import com.paylink.config.Role;
import com.paylink.support.service.AccountBlockService;
import com.paylink.support.service.AccountStatusView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Blocks and unblocks customer accounts (FR-21). Support and admin only (ADR-005). */
@RestController
@RequestMapping("/api/v1/support/customers")
@RequiresRole({Role.SUPPORT, Role.ADMIN})
@Tag(name = "Support", description = "Payment search and account blocking. Support and admin only.")
public class SupportAccountController {

    private final AccountBlockService accounts;

    public SupportAccountController(AccountBlockService accounts) {
        this.accounts = accounts;
    }

    @Operation(
            summary = "Block a customer account",
            description =
                    "A reason is required. Returns 409 when the account is already blocked and 400"
                            + " when the reason is missing. The change is audited with the actor.")
    @PostMapping("/{customerId}/block")
    public AccountStatusView block(
            @PathVariable UUID customerId, @RequestBody(required = false) ReasonRequest request) {
        return accounts.block(customerId, request == null ? null : request.reason());
    }

    @Operation(
            summary = "Unblock a customer account",
            description =
                    "The reason is optional. Returns 409 when the account is already active. The"
                            + " change is audited with the actor.")
    @PostMapping("/{customerId}/unblock")
    public AccountStatusView unblock(
            @PathVariable UUID customerId, @RequestBody(required = false) ReasonRequest request) {
        return accounts.unblock(customerId, request == null ? null : request.reason());
    }
}
