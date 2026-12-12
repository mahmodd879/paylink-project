package com.paylink.paylink.fees;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;

public class PromotionFeeStrategy implements FeeStrategy {

    private static final BigDecimal ZERO_FEE = new BigDecimal("0.00");

    private final FeeStrategy delegate;
    private final LocalDate start;
    private final LocalDate end;
    private final Clock clock;

    public PromotionFeeStrategy(FeeStrategy delegate, LocalDate start, LocalDate end, Clock clock) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
        this.start = Objects.requireNonNull(start, "start must not be null");
        this.end = Objects.requireNonNull(end, "end must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("promotion start must not be after end");
        }
    }

    @Override
    public BigDecimal calculate(BigDecimal amount) {
        return isActive() ? ZERO_FEE : delegate.calculate(amount);
    }

    private boolean isActive() {
        LocalDate today = LocalDate.now(clock);
        return !today.isBefore(start) && !today.isAfter(end);
    }
}