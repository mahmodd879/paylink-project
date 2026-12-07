package com.paylink.paylink.wallet;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "topup")
public class TopUp {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID topUpId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "wallet_id",
            nullable = false,
            updatable = false
    )
    private Wallet wallet;

    @Column(
            name = "customer_id",
            nullable = false,
            updatable = false
    )
    private UUID customerId;

    @Column(name = "agent_id", updatable = false)
    private UUID agentId;

    @Column(
            name = "amount",
            nullable = false,
            precision = 19,
            scale = 2,
            updatable = false
    )
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "method", nullable = false, length = 15, updatable = false)
    private TopUpMethod method;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private TopUpStatus status;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private LocalDateTime createdAt;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    protected TopUp() {
        // Required by JPA
    }

    public TopUp(
            UUID topUpId,
            Wallet wallet,
            UUID customerId,
            UUID agentId,
            BigDecimal amount,
            TopUpMethod method
    ) {
        this.topUpId = Objects.requireNonNull(topUpId);
        this.wallet = Objects.requireNonNull(wallet);
        this.customerId = Objects.requireNonNull(customerId);
        this.method = Objects.requireNonNull(method);

        Objects.requireNonNull(amount);

        if (amount.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Top-up amount must be positive"
            );
        }

        try {
            this.amount = amount.setScale(
                    2,
                    RoundingMode.UNNECESSARY
            );
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "Top-up amount cannot have more than 2 decimal places",
                    exception
            );
        }

        if (this.amount.precision() > 19) {
            throw new IllegalArgumentException(
                    "Top-up amount exceeds NUMERIC(19,2)"
            );
        }

        validateAgent(method, agentId);

        this.agentId = agentId;
        this.status = TopUpStatus.PENDING;
        this.createdAt = LocalDateTime.now();
        this.confirmedAt = null;
    }

    private void validateAgent(
            TopUpMethod method,
            UUID agentId
    ) {
        if (method == TopUpMethod.AGENT_CASH && agentId == null) {
            throw new IllegalArgumentException(
                    "Agent ID is required for cash top-ups"
            );
        }

        if (method == TopUpMethod.SIMULATED_CARD && agentId != null) {
            throw new IllegalArgumentException(
                    "Agent ID must be null for simulated card top-ups"
            );
        }
    }

    public void markSuccessful() {
        resolve(TopUpStatus.SUCCESSFUL);
        this.confirmedAt = LocalDateTime.now();
    }

    public void markFailed() {
        resolve(TopUpStatus.FAILED);
    }

    private void resolve(TopUpStatus finalStatus) {
        if (status != TopUpStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending top-ups can be resolved"
            );
        }

        this.status = finalStatus;
    }

    public UUID getTopUpId() {
        return topUpId;
    }

    public Wallet getWallet() {
        return wallet;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getAgentId() {
        return agentId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public TopUpMethod getMethod() {
        return method;
    }

    public TopUpStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }
}