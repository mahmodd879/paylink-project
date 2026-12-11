package com.paylink.paylink.fees;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PromotionFeeStrategyTest {

    private final FeeStrategy fixed = new FixedFeeStrategy(new BigDecimal("2.50"));
    private final LocalDate start = LocalDate.of(2026, 12, 10);
    private final LocalDate end = LocalDate.of(2026, 12, 20);

    private PromotionFeeStrategy at(String date) {
        Clock clock = Clock.fixed(Instant.parse(date + "T12:00:00Z"), ZoneOffset.UTC);
        return new PromotionFeeStrategy(fixed, start, end, clock);
    }

    @Test
    void feeIsZeroDuringPromotion() {
        assertEquals(new BigDecimal("0.00"), at("2026-12-15").calculate(new BigDecimal("100.00")));
    }

    @Test
    void feeIsZeroOnStartAndEndDates() {
        assertEquals(new BigDecimal("0.00"), at("2026-12-10").calculate(new BigDecimal("100.00")));
        assertEquals(new BigDecimal("0.00"), at("2026-12-20").calculate(new BigDecimal("100.00")));
    }

    @Test
    void normalFeeOutsidePromotion() {
        assertEquals(new BigDecimal("2.50"), at("2026-12-09").calculate(new BigDecimal("100.00")));
        assertEquals(new BigDecimal("2.50"), at("2026-12-21").calculate(new BigDecimal("100.00")));
    }
}