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
        if (min.compareTo(max) > 0) {
            throw new IllegalArgumentException("min must not be greater than max");
        }
    }

    @Override
    public FraudDecision check(FraudCheckRequest request) {
        BigDecimal amount = request.amount();
        if (amount.compareTo(min) < 0) {
            return rejectAmount("below the minimum", min);
        }
        if (amount.compareTo(max) > 0) {
            return rejectAmount("above the maximum", max);
        }
        return FraudDecision.allow();
    }

    private static FraudDecision rejectAmount(String relation, BigDecimal limit) {
        return FraudDecision.reject(
                "Amount is " + relation + " of " + limit.toPlainString() + " EGP");
    }
}