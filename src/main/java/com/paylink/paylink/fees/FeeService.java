package com.paylink.paylink.fees;

import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FeeBreakdown;
import com.paylink.paylink.payment.port.FeePort;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Objects;

public class FeeService implements FeePort {

    private final Map<BillerKey, FeeStrategy> strategies;
    private final BigDecimal commissionRate;

    public FeeService(Map<BillerKey, FeeStrategy> strategies, BigDecimal commissionRate) {
        this.strategies = Map.copyOf(Objects.requireNonNull(strategies, "strategies must not be null"));
        this.commissionRate = Objects.requireNonNull(commissionRate, "commissionRate must not be null");
    }

    @Override
    public FeeBreakdown calculateFee(BillerKey biller, BigDecimal amount) {
        FeeStrategy strategy = strategies.get(biller);
        if (strategy == null) {
            throw new IllegalArgumentException("No fee strategy configured for " + biller);
        }
        BigDecimal fee = strategy.calculate(amount);
        return new FeeBreakdown(fee, amount.add(fee));
    }

    @Override
    public BigDecimal commission(FeeBreakdown breakdown) {
        return breakdown.fee()
                .multiply(commissionRate)
                .setScale(2, RoundingMode.HALF_UP);
    }
}