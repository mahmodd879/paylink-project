package com.paylink.paylink.fraud;

import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;

import java.math.BigDecimal;
import java.util.Objects;

public class SingleAmountRule implements FraudRule {

    private final BigDecimal min;
    private final BigDecimal max;

    public SingleAmountRule(BigDecimal min, BigDecimal max) {
        this.min = Objects.requireNonNull(min, "min must not be null");
        this.max = Objects.requireNonNull(max, "max must not be null");
    }

    @Override
    public FraudDecision check(FraudCheckRequest request) {
        BigDecimal amount = request.amount();
        if (amount.compareTo(min) < 0) {
            return FraudDecision.reject("Amount is below the minimum of " + min.toPlainString() + " EGP");
        }
        if (amount.compareTo(max) > 0) {
            return FraudDecision.reject("Amount is above the maximum of " + max.toPlainString() + " EGP");
        }
        return FraudDecision.allow();
    }
}