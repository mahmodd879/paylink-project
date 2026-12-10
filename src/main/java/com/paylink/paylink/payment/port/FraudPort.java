package com.paylink.paylink.payment.port;

/** Outbound port for the fraud module owned by Nada (FR-9). */
public interface FraudPort {

    /** Checks a payment request against the fraud rules. */
    FraudDecision check(FraudCheckRequest request);
}
