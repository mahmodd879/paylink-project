package com.paylink.paylink.wallet;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "ledger_entry")
public class LedgerEntry {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID entryId;

    @Column(name = "payment_id")
    private UUID paymentId;

    @Column(name = "hold_id")
    private UUID holdId;

    @Column(name = "topup_id")
    private UUID topupId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 20)
    private LedgerEntryType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "bucket", nullable = false, length = 10)
    private BalanceBucket balanceBucket;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "created_by", nullable = false, length = 50)
    private String createdBy;

    @Column(name = "reason", nullable = false, length = 255)
    private String reason;

    @Column(name = "adjustment_of_entry_id")
    private UUID adjustmentOfEntryId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_id", nullable = false)
    private Wallet wallet;

    protected LedgerEntry() {
        // Required by JPA
    }

    public LedgerEntry(
            UUID entryId,
            BigDecimal amount,
            BalanceBucket balanceBucket,
            LedgerEntryType type,
            UUID paymentId,
            UUID holdId,
            UUID topupId,
            String createdBy,
            String reason,
            UUID adjustmentOfEntryId,
            LocalDateTime createdAt
    ) {
        this.entryId = Objects.requireNonNull(entryId);
        this.amount = Objects.requireNonNull(amount);
        this.balanceBucket = Objects.requireNonNull(balanceBucket);
        this.type = Objects.requireNonNull(type);
        this.createdBy = Objects.requireNonNull(createdBy);
        this.reason = Objects.requireNonNull(reason);
        this.createdAt = Objects.requireNonNull(createdAt);

        this.paymentId = paymentId;
        this.holdId = holdId;
        this.topupId = topupId;
        this.adjustmentOfEntryId = adjustmentOfEntryId;

        if (amount.signum() == 0) {
            throw new IllegalArgumentException(
                    "Ledger entry amount cannot be zero"
            );
        }

        if (amount.scale() > 2 || amount.precision() > 19) {
            throw new IllegalArgumentException(
                    "Amount must fit NUMERIC(19,2)"
            );
        }

        if (createdBy.isBlank() || createdBy.length() > 50) {
            throw new IllegalArgumentException(
                    "Invalid createdBy value"
            );
        }

        if (reason.isBlank() || reason.length() > 255) {
            throw new IllegalArgumentException(
                    "Invalid reason"
            );
        }

        if (type == LedgerEntryType.ADJUSTMENT
                && adjustmentOfEntryId == null) {
            throw new IllegalArgumentException(
                    "An adjustment must reference the original entry"
            );
        }
    }

    public UUID getEntryId() {
        return entryId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BalanceBucket getBalanceBucket() {
        return balanceBucket;
    }

    public LedgerEntryType getType() {
        return type;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public UUID getHoldId() {
        return holdId;
    }

    public UUID getTopupId() {
        return topupId;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public String getReason() {
        return reason;
    }

    public UUID getAdjustmentOfEntryId() {
        return adjustmentOfEntryId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Wallet getWallet() {
        return wallet;
    }

    void assignWallet(Wallet wallet) {
        Objects.requireNonNull(wallet);

        if (this.wallet != null && this.wallet != wallet) {
            throw new IllegalStateException(
                    "Ledger entry already belongs to another wallet"
            );
        }

        this.wallet = wallet;
    }
}