package com.paylink.paylink.fees;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

public class PromotionFeeStrategy implements FeeStrategy {

    private static final BigDecimal ZERO_FEE = new BigDecimal("0.00");

    private final FeeStrategy delegate;
    private final LocalDate start;
    private final LocalDate end;
    private final Clock clock;

    public PromotionFeeStrategy(FeeStrategy delegate, LocalDate start, LocalDate end, Clock clock) {
        this.delegate = delegate;
        this.start = start;
        this.end = end;
        this.clock = clock;
    }

    @Override
    public BigDecimal calculate(BigDecimal amount) {
        LocalDate today = LocalDate.now(clock);
        boolean inPromotion = !today.isBefore(start) && !today.isAfter(end);
        return inPromotion ? ZERO_FEE : delegate.calculate(amount);
    }
}