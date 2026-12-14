package com.paylink.paylink.payment.port.fake;

import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;
import com.paylink.paylink.payment.port.FraudPort;

import java.util.ArrayList;
import java.util.List;

/** Scriptable fraud check used by payment tests. */
public class FakeFraudPort implements FraudPort {

    private final List<FraudCheckRequest> requests = new ArrayList<>();
    private FraudDecision decision = FraudDecision.allow();

    public FakeFraudPort allow() {
        this.decision = FraudDecision.allow();
        return this;
    }

    public FakeFraudPort reject(String reason) {
        this.decision = FraudDecision.reject(reason);
        return this;
    }

    @Override
    public FraudDecision check(FraudCheckRequest request) {
        requests.add(request);
        return decision;
    }

    public List<FraudCheckRequest> requests() {
        return List.copyOf(requests);
    }
}
