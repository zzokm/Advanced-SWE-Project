package com.paylink.notifications.service;

import com.paylink.notifications.api.NotificationHistoryPort;
import com.paylink.notifications.api.NotificationView;
import com.paylink.notifications.persistence.NotificationAttemptRepository;
import com.paylink.notifications.persistence.NotificationMessageEntity;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Read-only query service that returns chronological notification history for a payment (FR-20). */
@Service
public class NotificationHistoryService implements NotificationHistoryPort {

    private final NotificationMessageRepository messages;
    private final NotificationAttemptRepository attempts;

    public NotificationHistoryService(
            NotificationMessageRepository messages, NotificationAttemptRepository attempts) {
        this.messages = messages;
        this.attempts = attempts;
    }

    @Override
    public List<NotificationView> historyOf(UUID paymentId) {
        return messages.findByPaymentId(paymentId).stream()
                .sorted(Comparator.comparing(NotificationMessageEntity::getCreatedAt))
                .map(
                        message ->
                                new NotificationView(
                                        message.getEventName(),
                                        message.getChannel().name(),
                                        message.getStatus().name(),
                                        (int) attempts.countByMessageId(message.getId()),
                                        message.getCreatedAt()))
                .toList();
    }
}
