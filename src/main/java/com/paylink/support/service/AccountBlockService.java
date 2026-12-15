package com.paylink.support.service;

import com.paylink.audit.api.AuditEntry;
import com.paylink.audit.api.AuditPort;
import com.paylink.support.domain.AccountStatusConflictException;
import com.paylink.support.domain.InvalidSupportRequestException;
import com.paylink.support.port.AccountBlockPort;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Blocks and unblocks a customer account (FR-21). A block needs a reason, repeating a change is
 * refused without a second record, and every change is audited with the actor from the request
 * headers (ADR-005).
 */
@Service
public class AccountBlockService {

    /** audit_log.reason is VARCHAR(255). */
    private static final int REASON_MAX_LENGTH = 255;

    private final AccountBlockPort blocks;
    private final AuditPort audit;

    public AccountBlockService(AccountBlockPort blocks, AuditPort audit) {
        this.blocks = blocks;
        this.audit = audit;
    }

    @Transactional
    public AccountStatusView block(UUID customerId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new InvalidSupportRequestException("A reason is required to block an account");
        }
        String cleanReason = checkedReason(reason);
        if (blocks.isBlocked(customerId)) {
            throw new AccountStatusConflictException(customerId, "blocked");
        }
        blocks.block(customerId, cleanReason);
        audit.record(AuditEntry.byCurrentActor("ACCOUNT_BLOCKED", "CUSTOMER", customerId, cleanReason));
        return new AccountStatusView(customerId, "BLOCKED");
    }

    @Transactional
    public AccountStatusView unblock(UUID customerId, String reason) {
        String cleanReason = reason == null || reason.isBlank() ? null : checkedReason(reason);
        if (!blocks.isBlocked(customerId)) {
            throw new AccountStatusConflictException(customerId, "active");
        }
        blocks.unblock(customerId);
        audit.record(
                AuditEntry.byCurrentActor("ACCOUNT_UNBLOCKED", "CUSTOMER", customerId, cleanReason));
        return new AccountStatusView(customerId, "ACTIVE");
    }

    private static String checkedReason(String reason) {
        String trimmed = reason.trim();
        if (trimmed.length() > REASON_MAX_LENGTH) {
            throw new InvalidSupportRequestException(
                    "The reason must be at most " + REASON_MAX_LENGTH + " characters");
        }
        return trimmed;
    }
}
