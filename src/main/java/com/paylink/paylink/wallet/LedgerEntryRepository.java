package com.paylink.paylink.wallet;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface LedgerEntryRepository
        extends JpaRepository<LedgerEntry, UUID> {

    List<LedgerEntry> findByWallet_WalletIdOrderByCreatedAtAsc(
            UUID walletId
    );

    @Query("""
            select sum(e.amount)
            from LedgerEntry e
            where e.wallet.walletId = :walletId
              and e.balanceBucket = :bucket
            """)
    BigDecimal sumAmountByWalletAndBucket(
            @Param("walletId") UUID walletId,
            @Param("bucket") BalanceBucket bucket
    );

    boolean existsByTopupId(UUID topupId);
    boolean existsByPaymentIdAndType(UUID paymentId, LedgerEntryType type);
}