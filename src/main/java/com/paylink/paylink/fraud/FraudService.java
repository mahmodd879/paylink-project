package com.paylink.paylink.fraud;

import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;
import com.paylink.paylink.payment.port.FraudPort;

import java.util.List;
import java.util.Objects;

public class FraudService implements FraudPort {

    private static final String FAIL_CLOSED_REASON =
            "Unable to verify the payment, please try again later";

    private final List<FraudRule> rules;

    public FraudService(List<FraudRule> rules) {
        this.rules = List.copyOf(Objects.requireNonNull(rules, "rules must not be null"));
    }

    @Override
    public FraudDecision check(FraudCheckRequest request) {
        try {
            for (FraudRule rule : rules) {
                FraudDecision decision = rule.check(request);
                if (!decision.allowed()) {
                    return decision;
                }
            }
            return FraudDecision.allow();
        } catch (RuntimeException e) {
            return FraudDecision.reject(FAIL_CLOSED_REASON);
        }
    }
}