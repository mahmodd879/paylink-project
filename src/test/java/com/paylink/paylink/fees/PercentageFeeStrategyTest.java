package com.paylink.paylink.fees;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PercentageFeeStrategyTest {

    private final PercentageFeeStrategy strategy =
            new PercentageFeeStrategy(new BigDecimal("0.015"), new BigDecimal("1.00"));

    @Test
    void chargesOnePointFivePercentOfAmount() {
        assertEquals(new BigDecimal("3.00"), strategy.calculate(new BigDecimal("200.00")));
    }

    @Test
    void chargesMinimumOneEgpForSmallAmounts() {
        assertEquals(new BigDecimal("1.00"), strategy.calculate(new BigDecimal("10.00")));
    }
}