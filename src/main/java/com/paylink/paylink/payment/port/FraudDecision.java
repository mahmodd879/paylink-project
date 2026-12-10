package com.paylink.paylink.payment.port;

import java.util.Objects;

/** The result of a fraud check: allow the payment or reject it. */
public record FraudDecision(FraudOutcome outcome, String reason) {

    public FraudDecision {
        Objects.requireNonNull(outcome, "outcome");
    }

    public static FraudDecision allow() {
        return new FraudDecision(FraudOutcome.ALLOW, null);
    }

    public static FraudDecision reject(String reason) {
        return new FraudDecision(FraudOutcome.REJECT, reason);
    }

    public boolean allowed() {
        return outcome == FraudOutcome.ALLOW;
    }
}
