package com.paylink.paylink.fees;

import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FeeBreakdown;
import com.paylink.paylink.payment.port.FeePort;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class FeeService implements FeePort {

    private static final int SCALE = 2;

    private final Map<String, FeeStrategy> strategies;
    private final BigDecimal commissionRate;

    public FeeService(Map<String, FeeStrategy> strategies, BigDecimal commissionRate) {
        this.strategies = Map.copyOf(Objects.requireNonNull(strategies, "strategies must not be null"));
        this.commissionRate = Objects.requireNonNull(commissionRate, "commissionRate must not be null");
    }

    @Override
    public FeeBreakdown calculateFee(BillerKey biller, BigDecimal amount) {
        Objects.requireNonNull(amount, "amount must not be null");
        FeeStrategy strategy = strategyFor(biller);
        BigDecimal fee = strategy.calculate(amount).setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal total = amount.add(fee).setScale(SCALE, RoundingMode.HALF_UP);
        return new FeeBreakdown(fee, total);
    }

    @Override
    public BigDecimal commission(FeeBreakdown breakdown) {
        return breakdown.fee()
                .multiply(commissionRate)
                .setScale(SCALE, RoundingMode.HALF_UP);
    }

    private FeeStrategy strategyFor(BillerKey biller) {
        FeeStrategy strategy = strategies.get(biller.billerCode().toUpperCase(Locale.ROOT));
        if (strategy == null) {
            throw new IllegalArgumentException("No fee strategy configured for biller " + biller.billerCode());
        }
        return strategy;
    }
}