package com.paylink.paylink.wallet;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "hold",
        indexes = {
                @Index(
                        name = "idx_hold_wallet_id",
                        columnList = "wallet_id"
                )
        }
)
public class Hold {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID holdId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "wallet_id",
            nullable = false,
            updatable = false
    )
    private Wallet wallet;

    @Column(
            name = "payment_id",
            nullable = false,
            unique = true,
            updatable = false
    )
    private UUID paymentId;

    @Column(
            name = "amount",
            nullable = false,
            precision = 19,
            scale = 2,
            updatable = false
    )
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private HoldStatus status;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private LocalDateTime createdAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    protected Hold() {
        // Required by JPA
    }

    public Hold(
            UUID holdId,
            Wallet wallet,
            UUID paymentId,
            BigDecimal amount
    ) {
        this.holdId = Objects.requireNonNull(holdId);
        this.wallet = Objects.requireNonNull(wallet);
        this.paymentId = Objects.requireNonNull(paymentId);

        Objects.requireNonNull(amount);

        if (amount.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Hold amount must be positive"
            );
        }

        try {
            this.amount = amount.setScale(
                    2,
                    RoundingMode.UNNECESSARY
            );
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "Hold amount cannot have more than 2 decimal places",
                    exception
            );
        }

        if (this.amount.precision() > 19) {
            throw new IllegalArgumentException(
                    "Hold amount exceeds NUMERIC(19,2)"
            );
        }

        this.status = HoldStatus.ACTIVE;
        this.createdAt = LocalDateTime.now();
        this.resolvedAt = null;
    }

    public void capture() {
        resolve(HoldStatus.CAPTURED);
    }

    public void release() {
        resolve(HoldStatus.RELEASED);
    }

    private void resolve(HoldStatus finalStatus) {

        if (status != HoldStatus.ACTIVE) {
            throw new IllegalStateException(
                    "Only active holds can be resolved"
            );
        }

        this.status = finalStatus;
        this.resolvedAt = LocalDateTime.now();
    }

    public UUID getHoldId() {
        return holdId;
    }

    public Wallet getWallet() {
        return wallet;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public HoldStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }
}