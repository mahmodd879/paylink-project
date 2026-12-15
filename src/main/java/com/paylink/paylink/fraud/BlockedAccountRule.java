package com.paylink.paylink.fraud;

import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

public class BlockedAccountRule implements FraudRule {

    private final Predicate<UUID> isBlocked;

    public BlockedAccountRule(Predicate<UUID> isBlocked) {
        this.isBlocked = Objects.requireNonNull(isBlocked, "isBlocked must not be null");
    }

    @Override
    public FraudDecision check(FraudCheckRequest request) {
        if (isBlocked.test(request.customerId())) {
            return FraudDecision.reject("Account is blocked");
        }
        return FraudDecision.allow();
    }
}