package com.paylink.paylink.wallet;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LedgerEntryRepository
        extends JpaRepository<LedgerEntry, UUID> {

    List<LedgerEntry> findByWallet_WalletIdOrderByCreatedAtAsc(
            UUID walletId
    );
}