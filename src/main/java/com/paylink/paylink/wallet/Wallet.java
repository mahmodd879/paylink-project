package com.paylink.paylink.wallet;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "wallet")
public class Wallet {

    @Id
    @Column(name = "id", nullable = false)
    private UUID walletId;

    @Column(name = "account_holder_id", nullable = false)
    private UUID accountHolderId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(
            mappedBy = "wallet",
            cascade = {CascadeType.PERSIST, CascadeType.MERGE},
            fetch = FetchType.LAZY
    )
    private List<LedgerEntry> ledgerEntries = new ArrayList<>();

    protected Wallet() {
        // Required by JPA
    }

    public Wallet(UUID walletId, UUID accountHolderId, String currency) {
        this.walletId = Objects.requireNonNull(walletId);
        this.accountHolderId = Objects.requireNonNull(accountHolderId);

        if (currency == null || currency.isBlank() || currency.length() != 3) {
            throw new IllegalArgumentException(
                    "Currency must contain exactly 3 characters"
            );
        }

        this.currency = currency;
        this.version = 0;
        this.createdAt = LocalDateTime.now();
    }

    public void recordEntry(LedgerEntry entry) {
        Objects.requireNonNull(entry);

        boolean alreadyExists = ledgerEntries.stream()
                .anyMatch(existing ->
                        existing.getEntryId().equals(entry.getEntryId())
                );

        if (alreadyExists) {
            throw new IllegalArgumentException(
                    "Ledger entry already exists"
            );
        }

        entry.assignWallet(this);
        ledgerEntries.add(entry);
    }

    public BigDecimal getAvailableBalance() {
        return calculateBalance(BalanceBucket.AVAILABLE);
    }

    public BigDecimal getHeldBalance() {
        return calculateBalance(BalanceBucket.HELD);
    }

    private BigDecimal calculateBalance(BalanceBucket bucket) {
        return ledgerEntries.stream()
                .filter(entry -> entry.getBalanceBucket() == bucket)
                .map(LedgerEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public UUID getWalletId() {
        return walletId;
    }

    public UUID getAccountHolderId() {
        return accountHolderId;
    }

    public String getCurrency() {
        return currency;
    }

    public long getVersion() {
        return version;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}