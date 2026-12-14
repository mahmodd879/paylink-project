package com.paylink.paylink.fraud;

import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;

public interface FraudRule {

    FraudDecision check(FraudCheckRequest request);
}