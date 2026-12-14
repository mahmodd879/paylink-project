package com.paylink.paylink.fees;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public class PercentageFeeStrategy implements FeeStrategy {

    private final BigDecimal rate;
    private final BigDecimal minimumFee;

    public PercentageFeeStrategy(BigDecimal rate, BigDecimal minimumFee) {
        this.rate = Objects.requireNonNull(rate, "rate must not be null");
        this.minimumFee = Objects.requireNonNull(minimumFee, "minimumFee must not be null")
                .setScale(2, RoundingMode.HALF_UP);
    }
    
    @Override
    public BigDecimal calculate(BigDecimal amount) {
        BigDecimal fee = amount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        return fee.max(minimumFee);
    }
}