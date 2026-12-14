package com.paylink.notifications.persistence;

import com.paylink.notifications.domain.NotificationChannel;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationMessageRepository
        extends JpaRepository<NotificationMessageEntity, UUID> {

    boolean existsByPaymentIdAndEventNameAndChannel(
            UUID paymentId, String eventName, NotificationChannel channel);

    List<NotificationMessageEntity> findByPaymentId(UUID paymentId);
}
