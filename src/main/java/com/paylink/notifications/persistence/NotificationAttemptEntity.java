package com.paylink.notifications.persistence;

import com.paylink.notifications.domain.AttemptResult;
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

/** One delivery attempt of a message, with its time and result (FR-23, criterion 5). */
@Entity
@Table(
        name = "notification_attempts",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_notification_attempt",
                        columnNames = {"message_id", "attempt_number"}))
public class NotificationAttemptEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false)
    private UUID id;

    @Column(name = "message_id", nullable = false, updatable = false)
    private UUID messageId;

    @Column(name = "attempt_number", nullable = false, updatable = false)
    private int attemptNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false, length = 20, updatable = false)
    private AttemptResult result;

    @Column(name = "error_message", length = 500, updatable = false)
    private String errorMessage;

    @Column(name = "attempted_at", nullable = false, updatable = false)
    private Instant attemptedAt;

    protected NotificationAttemptEntity() {}

    public NotificationAttemptEntity(
            UUID messageId, int attemptNumber, AttemptResult result, String errorMessage) {
        this.messageId = messageId;
        this.attemptNumber = attemptNumber;
        this.result = result;
        this.errorMessage = errorMessage;
        this.attemptedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public int getAttemptNumber() {
        return attemptNumber;
    }

    public AttemptResult getResult() {
        return result;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getAttemptedAt() {
        return attemptedAt;
    }
}
