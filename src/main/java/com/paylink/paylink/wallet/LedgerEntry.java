package com.paylink.paylink.wallet;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @Column(name = "entry_id")
    private UUID entryId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "balance_bucket", nullable = false)
    private BalanceBucket balanceBucket;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LedgerEntryType type;

    @Column(nullable = false)
    private String reference;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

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
            String reference,
            Instant createdAt
    ) {
        this.entryId = Objects.requireNonNull(entryId);
        this.amount = Objects.requireNonNull(amount);
        this.balanceBucket = Objects.requireNonNull(balanceBucket);
        this.type = Objects.requireNonNull(type);
        this.reference = Objects.requireNonNull(reference);
        this.createdAt = Objects.requireNonNull(createdAt);

        if (amount.signum() == 0) {
            throw new IllegalArgumentException(
                    "Ledger entry amount cannot be zero"
            );
        }

        if (reference.isBlank()) {
            throw new IllegalArgumentException(
                    "Reference cannot be blank"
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

    public String getReference() {
        return reference;
    }

    public Instant getCreatedAt() {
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