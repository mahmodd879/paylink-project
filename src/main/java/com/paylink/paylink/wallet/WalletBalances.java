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

        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException(
                    "Currency cannot be empty"
            );
        }
    }
}