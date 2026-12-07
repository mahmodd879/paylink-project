package com.paylink.paylink.wallet;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.util.Objects;

@ConfigurationProperties(prefix = "paylink.topup")
public record TopUpLimitsProperties(
        BigDecimal minAmount,
        BigDecimal maxAmount
) {

    public TopUpLimitsProperties {
        Objects.requireNonNull(
                minAmount,
                "paylink.topup.min-amount must be configured"
        );
        Objects.requireNonNull(
                maxAmount,
                "paylink.topup.max-amount must be configured"
        );

        if (minAmount.compareTo(maxAmount) > 0) {
            throw new IllegalArgumentException(
                    "min-amount cannot be greater than max-amount"
            );
        }
    }
}