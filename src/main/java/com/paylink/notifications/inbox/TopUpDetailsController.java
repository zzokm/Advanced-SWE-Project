package com.paylink.notifications.inbox;

import com.paylink.accounts.api.TransactionView;
import com.paylink.accounts.domain.EntryType;
import com.paylink.accounts.persistence.LedgerEntryRepository;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class TopUpDetailsController {
    private final WorkspaceSessions sessions;
    private final NotificationMessageRepository messages;
    private final LedgerEntryRepository ledger;

    public TopUpDetailsController(WorkspaceSessions sessions, NotificationMessageRepository messages,
            LedgerEntryRepository ledger) {
        this.sessions = sessions;
        this.messages = messages;
        this.ledger = ledger;
    }

    @GetMapping("/api/v1/workspace/top-ups/{notificationId}")
    public TransactionView topUp(@RequestHeader(value = "Authorization", required = false) String auth,
            @PathVariable UUID notificationId) {
        var notice = messages.findByIdAndCustomerIdAndChannel(notificationId, sessions.customer(auth), NotificationChannel.PUSH)
                .filter(message -> "wallet.topup".equals(message.getEventName()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return ledger.findById(notice.getEventId()).filter(entry -> entry.getEntryType() == EntryType.TOP_UP)
                .map(entry -> new TransactionView(entry.getId(), entry.getEntryType().name(), entry.getDirection().name(),
                        entry.getAmount(), null, entry.getReason(), entry.getCorrelationId(), entry.getCreatedAt()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
