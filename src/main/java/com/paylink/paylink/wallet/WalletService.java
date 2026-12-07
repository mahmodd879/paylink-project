package com.paylink.paylink.wallet;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface WalletService {

    UUID hold(UUID walletId, BigDecimal amount, UUID paymentId);

    void capture(UUID holdId);

    void release(UUID holdId);

    WalletBalances getBalances(UUID walletId);

    List<TransactionView> getTransactionHistory(UUID walletId);

    /** Credits a wallet for a successful top-up (card or agent cash). */
    void credit(
            UUID walletId,
            BigDecimal amount,
            String reason,
            UUID topUpId
    );

    /** Credits an agent's commission for a completed payment (FR-17). */
    void creditCommission(
            UUID walletId,
            BigDecimal amount,
            UUID paymentId
    );

    /** Returns money to a customer after an approved refund (FR-27). */
    void refund(
            UUID walletId,
            BigDecimal amount,
            UUID paymentId,
            String reason
    );

    /**
     * Financial correction (Q-17): adds a new ADJUSTMENT entry linked to
     * the original one. The original entry is never changed.
     */
    void adjust(
            UUID originalEntryId,
            BigDecimal amount,
            String reason,
            String actor
    );

    UUID createWallet(UUID accountHolderId);
    UUID findWalletId(UUID accountHolderId);
}