package com.paylink.paylink.payment.adapter.simulated;

import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;
import com.paylink.paylink.payment.port.FraudPort;

/**
 * Allows every payment for the demo. Nada's Chain of Responsibility will
 * replace this bean with the real blocked-account, limit and velocity rules.
 */
public class SimulatedFraudPort implements FraudPort {

    @Override
    public FraudDecision check(FraudCheckRequest request) {
        return FraudDecision.allow();
    }
}
