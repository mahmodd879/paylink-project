package com.paylink.paylink.fees;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public class TieredFeeStrategy implements FeeStrategy {

    private final BigDecimal threshold;
    private final BigDecimal lowFee;
    private final BigDecimal highFee;

    public TieredFeeStrategy(BigDecimal threshold, BigDecimal lowFee, BigDecimal highFee) {
        this.threshold = Objects.requireNonNull(threshold, "threshold must not be null");
        this.lowFee = Objects.requireNonNull(lowFee, "lowFee must not be null")
                .setScale(2, RoundingMode.HALF_UP);
        this.highFee = Objects.requireNonNull(highFee, "highFee must not be null")
                .setScale(2, RoundingMode.HALF_UP);
    }
    
    @Override
    public BigDecimal calculate(BigDecimal amount) {
        return amount.compareTo(threshold) <= 0 ? lowFee : highFee;
    }
}