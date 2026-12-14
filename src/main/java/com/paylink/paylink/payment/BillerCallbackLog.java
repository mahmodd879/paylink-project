package com.paylink.paylink.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * One asynchronous biller callback delivery (FR-14, AC-02).
 *
 * <p>The payment state decides whether a callback is applied, ignored as a
 * duplicate or rejected. This row is the audit trail: it keeps all three
 * outcomes so support can prove that a repeated callback was logged and never
 * processed twice (hard case #6).</p>
 */
@Entity
@Table(name = "callback_log")
public class BillerCallbackLog {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID callbackId;

    @Column(name = "payment_reference", nullable = false, length = 40)
    private String paymentReference;

    @Column(name = "success", nullable = false)
    private boolean success;

    @Column(name = "biller_reference", length = 60)
    private String billerReference;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 20)
    private BillerCallbackOutcome outcome;

    @Column(name = "received_at", nullable = false, updatable = false)
    private LocalDateTime receivedAt;

    protected BillerCallbackLog() {
        // Required by JPA
    }

    public BillerCallbackLog(
            UUID callbackId,
            String paymentReference,
            boolean success,
            String billerReference,
            String failureReason,
            BillerCallbackOutcome outcome,
            LocalDateTime receivedAt
    ) {
        this.callbackId = Objects.requireNonNull(callbackId, "callbackId");
        this.paymentReference = Objects.requireNonNull(
                paymentReference,
                "paymentReference"
        );
        this.success = success;
        this.billerReference = billerReference;
        this.failureReason = failureReason;
        this.outcome = Objects.requireNonNull(outcome, "outcome");
        this.receivedAt = Objects.requireNonNull(receivedAt, "receivedAt");
    }

    /** Builds the row for one callback delivery. */
    public static BillerCallbackLog of(
            String paymentReference,
            boolean success,
            String billerReference,
            String failureReason,
            BillerCallbackOutcome outcome,
            LocalDateTime receivedAt
    ) {
        return new BillerCallbackLog(
                UUID.randomUUID(),
                paymentReference,
                success,
                billerReference,
                failureReason,
                outcome,
                receivedAt
        );
    }

    public UUID getCallbackId() {
        return callbackId;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getBillerReference() {
        return billerReference;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public BillerCallbackOutcome getOutcome() {
        return outcome;
    }

    public LocalDateTime getReceivedAt() {
        return receivedAt;
    }
}
