package com.paylink.paylink.payment.port;

/**
 * Outbound port for the fraud module owned by Nada (FR-9, FR-18, FR-19).
 *
 * <p>Called once for every new payment, before any money is held. A
 * business rejection (blocked account, amount limit, daily limit or
 * velocity) must be returned as {@link FraudDecision#reject}, not thrown.
 * A technical failure must fail closed: never silently allow a payment
 * because the fraud module is unavailable. Replaying an idempotent request
 * must not run the checks again.</p>
 */
public interface FraudPort {

    /** Checks a payment request against the fraud rules. */
    FraudDecision check(FraudCheckRequest request);
}
