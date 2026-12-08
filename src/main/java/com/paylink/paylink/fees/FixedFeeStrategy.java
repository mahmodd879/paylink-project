package com.paylink.paylink.fees;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class FixedFeeStrategy {

    private final BigDecimal fee;

    public FixedFeeStrategy(BigDecimal fee) {
        this.fee = fee;
    }

    public BigDecimal calculate(BigDecimal amount) {
        return fee.setScale(2, RoundingMode.HALF_UP);
    }
}
