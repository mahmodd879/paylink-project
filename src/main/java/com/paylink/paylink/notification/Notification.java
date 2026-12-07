package com.paylink.paylink.notification;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/** One row per payment event and channel (FR-23 AC-03). */
@Entity
@Table(name = "notification")
public class Notification {

    private static final int MAX_MESSAGE = 500;
    private static final int MAX_ERROR = 255;

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID notificationId;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false, length = 20,
            updatable = false)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 10,
            updatable = false)
    private NotificationChannel channel;

    @Column(name = "message", nullable = false, length = MAX_MESSAGE,
            updatable = false)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 12)
    private NotificationStatus status;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "last_error", length = MAX_ERROR)
    private String lastError;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Notification() {
        // Required by JPA
    }

    public Notification(
            UUID notificationId,
            UUID paymentId,
            UUID customerId,
            NotificationType type,
            NotificationChannel channel,
            String message
    ) {
        this.notificationId = Objects.requireNonNull(notificationId);
        this.paymentId = Objects.requireNonNull(paymentId);
        this.customerId = Objects.requireNonNull(customerId);
        this.type = Objects.requireNonNull(type);
        this.channel = Objects.requireNonNull(channel);

        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException(
                    "Notification message cannot be blank"
            );
        }

        this.message = truncate(message, MAX_MESSAGE);
        this.status = NotificationStatus.PENDING;
        this.attempts = 0;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    public void recordAttempt() {
        requirePending();
        this.attempts++;
        this.updatedAt = LocalDateTime.now();
    }

    public void recordError(String error) {
        requirePending();
        this.lastError = truncate(
                error == null ? "Unknown delivery error" : error,
                MAX_ERROR
        );
        this.updatedAt = LocalDateTime.now();
    }

    public void markDelivered() {
        requirePending();
        this.status = NotificationStatus.DELIVERED;
        this.lastError = null;
        this.updatedAt = LocalDateTime.now();
    }

    public void markUndelivered() {
        requirePending();
        this.status = NotificationStatus.UNDELIVERED;
        this.updatedAt = LocalDateTime.now();
    }

    private void requirePending() {
        if (status != NotificationStatus.PENDING) {
            throw new IllegalStateException(
                    "Notification is already " + status
            );
        }
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    public UUID getNotificationId() {
        return notificationId;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public NotificationType getType() {
        return type;
    }

    public NotificationChannel getChannel() {
        return channel;
    }

    public String getMessage() {
        return message;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public String getLastError() {
        return lastError;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
