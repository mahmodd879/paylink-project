package com.paylink.paylink.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/** One row of the payment status trail (FR-11), kept for auditing. */
@Entity
@Table(
        name = "payment_status_history",
        indexes = @Index(
                name = "idx_payment_status_history_payment_id",
                columnList = "payment_id"
        )
)
public class PaymentStatusHistory {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID historyId;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 15)
    private PaymentState fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 15)
    private PaymentState toStatus;

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "changed_by", nullable = false, length = 50)
    private String changedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected PaymentStatusHistory() {
        // Required by JPA
    }

    public PaymentStatusHistory(
            UUID historyId,
            UUID paymentId,
            PaymentState fromStatus,
            PaymentState toStatus,
            String reason,
            String changedBy,
            LocalDateTime createdAt
    ) {
        this.historyId = Objects.requireNonNull(historyId, "historyId");
        this.paymentId = Objects.requireNonNull(paymentId, "paymentId");
        this.fromStatus = fromStatus;
        this.toStatus = Objects.requireNonNull(toStatus, "toStatus");
        this.reason = reason;
        this.changedBy = Objects.requireNonNull(changedBy, "changedBy");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    /** Builds the history row for a payment transition. */
    public static PaymentStatusHistory of(
            Payment payment,
            PaymentState fromStatus,
            String reason,
            String changedBy,
            LocalDateTime createdAt
    ) {
        Objects.requireNonNull(payment, "payment");

        return new PaymentStatusHistory(
                UUID.randomUUID(),
                payment.getPaymentId(),
                fromStatus,
                payment.getState(),
                reason,
                changedBy,
                createdAt
        );
    }

    public UUID getHistoryId() {
        return historyId;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public PaymentState getFromStatus() {
        return fromStatus;
    }

    public PaymentState getToStatus() {
        return toStatus;
    }

    public String getReason() {
        return reason;
    }

    public String getChangedBy() {
        return changedBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
