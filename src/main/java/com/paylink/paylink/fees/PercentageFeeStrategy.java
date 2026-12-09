package com.paylink.paylink.fees;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class PercentageFeeStrategy {
    private final BigDecimal rate;
    private final BigDecimal minimumFee;

    public PercentageFeeStrategy(BigDecimal rate, BigDecimal minimumFee) {
        this.rate = rate;
        this.minimumFee = minimumFee.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculate(BigDecimal amount) {
        BigDecimal fee = amount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        return fee.max(minimumFee);
    }
}