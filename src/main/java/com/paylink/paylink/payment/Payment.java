package com.paylink.paylink.payment;

import com.paylink.paylink.payment.inquiry.BillAmounts;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * One bill payment attempt (FR-9). The entity owns its lifecycle: every move
 * goes through the {@link PaymentStateMachine}, so an illegal transition
 * fails fast instead of leaving the payment in a corrupt state.
 */
@Entity
@Table(
        name = "payment",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_payment_customer_idempotency",
                columnNames = {"customer_id", "idempotency_key"}
        ),
        indexes = {
                @Index(
                        name = "idx_payment_customer_id",
                        columnList = "customer_id"
                ),
                @Index(
                        name = "idx_payment_bill_inquiry_id",
                        columnList = "bill_inquiry_id"
                ),
                @Index(name = "idx_payment_state", columnList = "state")
        }
)
public class Payment {

    private static final PaymentStateMachine STATE_MACHINE =
            new PaymentStateMachine();

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(
            name = "reference",
            nullable = false,
            unique = true,
            length = 40,
            updatable = false
    )
    private String reference;

    @Column(
            name = "idempotency_key",
            nullable = false,
            length = 80,
            updatable = false
    )
    private String idempotencyKey;

    @Column(
            name = "request_hash",
            nullable = false,
            length = 64,
            updatable = false
    )
    private String requestHash;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Column(name = "wallet_id", nullable = false, updatable = false)
    private UUID walletId;

    @Column(name = "agent_id", updatable = false)
    private UUID agentId;

    @Column(name = "service_id", nullable = false, updatable = false)
    private UUID serviceId;

    @Column(name = "bill_inquiry_id", nullable = false, updatable = false)
    private UUID billInquiryId;

    @Column(
            name = "bill_amount",
            nullable = false,
            precision = 19,
            scale = 2,
            updatable = false
    )
    private BigDecimal billAmount;

    @Column(
            name = "service_fee",
            nullable = false,
            precision = 19,
            scale = 2,
            updatable = false
    )
    private BigDecimal serviceFee;

    @Column(
            name = "total_amount",
            nullable = false,
            precision = 19,
            scale = 2,
            updatable = false
    )
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, length = 15)
    private PaymentState state;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Column(name = "biller_reference", length = 60)
    private String billerReference;

    @Column(name = "hold_id")
    private UUID holdId;

    @Column(name = "unknown_at")
    private LocalDateTime unknownAt;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    /**
     * Null until the first insert, so Spring Data treats a new payment as new
     * and persists it instead of merging a detached copy.
     */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Payment() {
        // Required by JPA
    }

    public Payment(
            UUID paymentId,
            String reference,
            String idempotencyKey,
            String requestHash,
            UUID customerId,
            UUID walletId,
            UUID agentId,
            UUID serviceId,
            UUID billInquiryId,
            BillAmounts amounts,
            LocalDateTime createdAt
    ) {
        this.paymentId = Objects.requireNonNull(paymentId, "paymentId");
        this.reference = Objects.requireNonNull(reference, "reference");
        this.idempotencyKey = Objects.requireNonNull(
                idempotencyKey,
                "idempotencyKey"
        );
        this.requestHash = Objects.requireNonNull(requestHash, "requestHash");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.walletId = Objects.requireNonNull(walletId, "walletId");
        this.agentId = agentId;
        this.serviceId = Objects.requireNonNull(serviceId, "serviceId");
        this.billInquiryId = Objects.requireNonNull(
                billInquiryId,
                "billInquiryId"
        );

        BillAmounts checked = Objects.requireNonNull(amounts, "amounts");
        this.billAmount = checked.billAmount();
        this.serviceFee = checked.serviceFee();
        this.totalAmount = checked.totalAmount();

        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.updatedAt = createdAt;
        this.state = PaymentState.INITIATED;
    }

    /** Reserves the total amount on the wallet and records the hold id. */
    public void markFundsHeld(UUID holdId, LocalDateTime at) {
        STATE_MACHINE.assertTransition(
                state,
                PaymentState.FUNDS_HELD
        );
        this.holdId = Objects.requireNonNull(holdId, "holdId");
        this.state = PaymentState.FUNDS_HELD;
        touch(at);
    }

    /** Sends the instruction to the biller. */
    public void markSentToBiller(LocalDateTime at) {
        STATE_MACHINE.assertTransition(
                state,
                PaymentState.SENT_TO_BILLER
        );
        this.state = PaymentState.SENT_TO_BILLER;
        touch(at);
    }

    /** The biller confirmed the payment. */
    public void markCompleted(String billerReference, LocalDateTime at) {
        STATE_MACHINE.assertTransition(state, PaymentState.COMPLETED);
        this.billerReference = Objects.requireNonNull(
                billerReference,
                "billerReference"
        );
        this.failureReason = null;
        this.state = PaymentState.COMPLETED;
        touch(at);
    }

    /** The outcome is unknown; the hold stays reserved. */
    public void markUnknown(String reason, LocalDateTime at) {
        STATE_MACHINE.assertTransition(state, PaymentState.UNKNOWN);
        this.failureReason = reason;

        if (this.unknownAt == null) {
            this.unknownAt = Objects.requireNonNull(at, "at");
        }

        this.state = PaymentState.UNKNOWN;
        touch(at);
    }

    /** Counts one status check that ended without a final answer. */
    public void advanceRetry() {
        if (state != PaymentState.UNKNOWN) {
            throw new InvalidPaymentTransitionException(
                    "Retries are only possible while the payment is UNKNOWN"
            );
        }

        this.retryCount++;
    }

    /** The biller refused the payment; the hold must be released. */
    public void markFailed(String reason, LocalDateTime at) {
        STATE_MACHINE.assertTransition(state, PaymentState.FAILED);
        this.failureReason = reason;
        this.state = PaymentState.FAILED;
        touch(at);
    }

    /** The hold was released back to the wallet. */
    public void markRefunded(LocalDateTime at) {
        STATE_MACHINE.assertTransition(state, PaymentState.REFUNDED);
        this.state = PaymentState.REFUNDED;
        touch(at);
    }

    /** The payment was refused before any money was held. */
    public void reject(String reason, LocalDateTime at) {
        STATE_MACHINE.assertTransition(state, PaymentState.REJECTED);
        this.failureReason = reason;
        this.state = PaymentState.REJECTED;
        touch(at);
    }

    /** Tells whether the lifecycle is closed. */
    public boolean isFinal() {
        return STATE_MACHINE.isFinal(state);
    }

    /**
     * The moment the idempotency key stops replaying this payment. The value
     * is derived from {@code created_at} and the configured retention, so the
     * payment row keeps one source of truth and no column can drift.
     */
    public LocalDateTime idempotencyExpiresAt(Duration retention) {
        return createdAt.plus(
                Objects.requireNonNull(retention, "retention")
        );
    }

    private void touch(LocalDateTime at) {
        this.updatedAt = Objects.requireNonNull(at, "at");
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public String getReference() {
        return reference;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getWalletId() {
        return walletId;
    }

    public UUID getAgentId() {
        return agentId;
    }

    public UUID getServiceId() {
        return serviceId;
    }

    public UUID getBillInquiryId() {
        return billInquiryId;
    }

    public BigDecimal getBillAmount() {
        return billAmount;
    }

    public BigDecimal getServiceFee() {
        return serviceFee;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public PaymentState getState() {
        return state;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public String getBillerReference() {
        return billerReference;
    }

    public UUID getHoldId() {
        return holdId;
    }

    public LocalDateTime getUnknownAt() {
        return unknownAt;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public Long getVersion() {
        return version;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
