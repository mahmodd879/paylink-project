package com.paylink.paylink.wallet;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "wallets")
public class Wallet {

    @Id
    @Column(name = "wallet_id", nullable = false)
    private UUID walletId;

    @Column(nullable = false, length = 3)
    private String currency;

    @OneToMany(
            mappedBy = "wallet",
            cascade = {CascadeType.PERSIST, CascadeType.MERGE},
            fetch = FetchType.LAZY
    )
    private List<LedgerEntry> ledgerEntries = new ArrayList<>();

    protected Wallet() {
        // Required by JPA
    }

    public Wallet(UUID walletId, String currency) {
        this.walletId = Objects.requireNonNull(walletId);

        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException(
                    "Currency cannot be empty"
            );
        }

        this.currency = currency;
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
                .filter(entry ->
                        entry.getBalanceBucket() == bucket
                )
                .map(LedgerEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public UUID getWalletId() {
        return walletId;
    }

    public String getCurrency() {
        return currency;
    }
}