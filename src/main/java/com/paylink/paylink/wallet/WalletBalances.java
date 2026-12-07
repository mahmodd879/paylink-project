package com.paylink.paylink.wallet;

import java.math.BigDecimal;
import java.util.Objects;

public record WalletBalances(
        BigDecimal availableBalance,
        BigDecimal heldBalance,
        String currency
) {
    public WalletBalances {
        Objects.requireNonNull(availableBalance);
        Objects.requireNonNull(heldBalance);

        if (availableBalance.signum() < 0 ||
                heldBalance.signum() < 0) {
            throw new IllegalArgumentException(
                    "Wallet balances cannot be negative"
            );
        }

        if (currency == null || currency.length() != 3) {
            throw new IllegalArgumentException(
                    "Currency must contain exactly 3 characters"
            );
        }
    }
}