package com.paylink.paylink.biller.catalog;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BillerAmountRangeTest {
    @Test
    void rejectsMinimumAmountGreaterThanMaximumAmount() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new BillerAmountRange(
                        new BigDecimal("10.01"),
                        new BigDecimal("10.00")
                )
        );
    }
    @Test
void acceptsEqualMinimumAndMaximumAmounts() {
    BillerAmountRange range = new BillerAmountRange(
            new BigDecimal("10.00"),
            new BigDecimal("10.00")
    );

    assertEquals(
            0,
            range.minimumAmount().compareTo(range.maximumAmount())
    );
}
@Test
void rejectsNegativeMinimumAmount() {
    assertThrows(
            IllegalArgumentException.class,
            () -> new BillerAmountRange(
                    new BigDecimal("-0.01"),
                    new BigDecimal("100.00")
            )
    );
}
}