package com.paylink.paylink.wallet;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "paylink.topup")
public record TopUpLimitsProperties(
        BigDecimal minAmount,
        BigDecimal maxAmount
) {
}