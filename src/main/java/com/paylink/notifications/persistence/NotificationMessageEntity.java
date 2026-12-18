package com.paylink.notifications.persistence;

import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.domain.NotificationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

/** One message for one payment event on one channel. Unique per payment, event and channel. */
@Entity
@Table(
        name = "notification_messages",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_notification_once",
                        columnNames = {"payment_id", "event_name", "channel"}))
public class NotificationMessageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false)
    private UUID id;

    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "event_name", nullable = false, length = 100, updatable = false)
    private String eventName;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 20, updatable = false)
    private NotificationChannel channel;

    @Column(name = "template_key", nullable = false, length = 100, updatable = false)
    private String templateKey;

    @Column(name = "recipient", length = 255, updatable = false)
    private String recipient;

    @Column(name = "body", nullable = false, length = 2000, updatable = false)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private NotificationStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected NotificationMessageEntity() {}

    public NotificationMessageEntity(
            UUID eventId,
            String eventName,
            UUID paymentId,
            UUID customerId,
            NotificationChannel channel,
            String templateKey,
            String recipient,
            String body) {
        this.eventId = eventId;
        this.eventName = eventName;
        this.paymentId = paymentId;
        this.customerId = customerId;
        this.channel = channel;
        this.templateKey = templateKey;
        this.recipient = recipient;
        this.body = body;
        this.status = NotificationStatus.PENDING;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    @Column(name = "read_at")
    private Instant readAt;

    public Instant getReadAt() { return readAt; }
    public void setReadAt(Instant readAt) { this.readAt = readAt; }

    public void markDelivered() {
        this.status = NotificationStatus.DELIVERED;
        this.updatedAt = Instant.now();
    }

    public void markUndelivered() {
        this.status = NotificationStatus.UNDELIVERED;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getEventName() {
        return eventName;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public NotificationChannel getChannel() {
        return channel;
    }

    public String getTemplateKey() {
        return templateKey;
    }

    public String getRecipient() {
        return recipient;
    }

    public String getBody() {
        return body;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
