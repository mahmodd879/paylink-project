package com.paylink.paylink.wallet;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.List;

public interface WalletService {

    UUID hold(
            UUID walletId,
            BigDecimal amount,
            UUID paymentId
    );

    void release(UUID holdId);

    void capture(UUID holdId);

    WalletBalances getBalances(UUID walletId);

    void credit(
            UUID walletId,
            BigDecimal amount,
            String reason,
            UUID topUpId
    );
    List<TransactionView> getTransactionHistory(UUID walletId);
}