package com.paylink.paylink.fees;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FixedFeeStrategyTest {

    @Test
    void electricityBillHasFixedFeeOf2Point50() {
        FixedFeeStrategy strategy = new FixedFeeStrategy(new BigDecimal("2.50"));

        BigDecimal fee = strategy.calculate(new BigDecimal("100.00"));

        assertEquals(new BigDecimal("2.50"), fee);
    }
}
