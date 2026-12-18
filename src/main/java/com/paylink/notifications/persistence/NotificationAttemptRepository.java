package com.paylink.notifications.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** JPA repository for recording and counting delivery attempts per notification message (FR-23). */
public interface NotificationAttemptRepository
        extends JpaRepository<NotificationAttemptEntity, UUID> {

    List<NotificationAttemptEntity> findByMessageIdOrderByAttemptNumber(UUID messageId);

    long countByMessageId(UUID messageId);
}
