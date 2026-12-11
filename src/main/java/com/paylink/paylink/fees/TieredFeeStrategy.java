package com.paylink.paylink.fees;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class TieredFeeStrategy {

    private final BigDecimal threshold;
    private final BigDecimal lowFee;
    private final BigDecimal highFee;

    public TieredFeeStrategy(BigDecimal threshold, BigDecimal lowFee, BigDecimal highFee) {
        this.threshold = threshold;
        this.lowFee = lowFee.setScale(2, RoundingMode.HALF_UP);
        this.highFee = highFee.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculate(BigDecimal amount) {
        if (amount.compareTo(threshold) <= 0) {
            return lowFee;
        }
        return highFee;
    }
}