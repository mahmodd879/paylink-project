package com.paylink.paylink.fraud;

import com.paylink.paylink.account.VerificationLevel;
import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;
import com.paylink.paylink.payment.port.PaymentHistoryPort;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

public class DailyLimitRule implements FraudRule {

    private final Function<UUID, VerificationLevel> levelOf;
    private final PaymentHistoryPort history;
    private final BigDecimal basicLimit;
    private final BigDecimal verifiedLimit;

    public DailyLimitRule(Function<UUID, VerificationLevel> levelOf,
                          PaymentHistoryPort history,
                          BigDecimal basicLimit,
                          BigDecimal verifiedLimit) {
        this.levelOf = Objects.requireNonNull(levelOf, "levelOf must not be null");
        this.history = Objects.requireNonNull(history, "history must not be null");
        this.basicLimit = Objects.requireNonNull(basicLimit, "basicLimit must not be null");
        this.verifiedLimit = Objects.requireNonNull(verifiedLimit, "verifiedLimit must not be null");
    }

    @Override
    public FraudDecision check(FraudCheckRequest request) {
        BigDecimal limit = limitFor(request);
        BigDecimal totalAfter = history.sumToday(request.customerId()).add(request.amount());

        if (totalAfter.compareTo(limit) > 0) {
            return FraudDecision.reject("Daily limit of " + limit.toPlainString() + " EGP exceeded");
        }
        return FraudDecision.allow();
    }

    private BigDecimal limitFor(FraudCheckRequest request) {
        return levelOf.apply(request.customerId()) == VerificationLevel.VERIFIED
                ? verifiedLimit
                : basicLimit;
    }
}