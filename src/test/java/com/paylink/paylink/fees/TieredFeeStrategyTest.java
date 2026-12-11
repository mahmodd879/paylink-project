package com.paylink.paylink.fees;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TieredFeeStrategyTest {

    private final TieredFeeStrategy strategy = new TieredFeeStrategy(
            new BigDecimal("200.00"),
            new BigDecimal("2.00"),
            new BigDecimal("4.00"));

    @Test
    void chargesLowFeeBelowThreshold() {
        assertEquals(new BigDecimal("2.00"), strategy.calculate(new BigDecimal("100.00")));
    }

    @Test
    void chargesLowFeeExactlyAtThreshold() {
        assertEquals(new BigDecimal("2.00"), strategy.calculate(new BigDecimal("200.00")));
    }

    @Test
    void chargesHighFeeAboveThreshold() {
        assertEquals(new BigDecimal("4.00"), strategy.calculate(new BigDecimal("200.01")));
    }
}