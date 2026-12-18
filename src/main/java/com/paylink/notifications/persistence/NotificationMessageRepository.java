package com.paylink.notifications.persistence;

import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.domain.NotificationStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** JPA repository for stored notification messages and idempotent per-channel lookup (FR-22). */
public interface NotificationMessageRepository
        extends JpaRepository<NotificationMessageEntity, UUID> {

    boolean existsByPaymentIdAndEventNameAndChannel(
            UUID paymentId, String eventName, NotificationChannel channel);

    org.springframework.data.domain.Page<NotificationMessageEntity> findByCustomerIdAndChannelOrderByCreatedAtDesc(
            UUID customerId, NotificationChannel channel, org.springframework.data.domain.Pageable pageable);

    long countByCustomerIdAndChannelAndReadAtIsNull(UUID customerId, NotificationChannel channel);

    java.util.Optional<NotificationMessageEntity> findByIdAndCustomerIdAndChannel(
            UUID id, UUID customerId, NotificationChannel channel);

    List<NotificationMessageEntity> findByPaymentId(UUID paymentId);

    List<NotificationMessageEntity> findByPaymentIdAndEventNameAndStatus(
            UUID paymentId, String eventName, NotificationStatus status);
}
