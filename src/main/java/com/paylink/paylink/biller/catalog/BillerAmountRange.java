package com.paylink.paylink.biller.catalog;

import java.math.BigDecimal;
import java.util.Objects;

public record BillerAmountRange(
        BigDecimal minimumAmount,
        BigDecimal maximumAmount
) {
    public BillerAmountRange {
        Objects.requireNonNull(minimumAmount, "minimumAmount");
        Objects.requireNonNull(maximumAmount, "maximumAmount");
        if (minimumAmount.compareTo(maximumAmount) > 0) {
    throw new IllegalArgumentException(
            "Minimum amount cannot exceed maximum amount"
    );
}
if (minimumAmount.compareTo(BigDecimal.ZERO) < 0) {
    throw new IllegalArgumentException(
            "Minimum amount cannot be negative"
    );
}
    }
}