package com.paylink.paylink.payment.adapter.simulated;

import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The demo fraud adapter allows every payment until Nada's rules land. */
class SimulatedFraudPortTest {

    @Test
    void check_allowsThePayment() {

        SimulatedFraudPort fraud = new SimulatedFraudPort();

        FraudDecision decision = fraud.check(new FraudCheckRequest(
                UUID.randomUUID(),
                null,
                new BillerKey("ELECTRO", "ELECTRICITY"),
                new BigDecimal("352.50")
        ));

        assertTrue(decision.allowed());
    }
}
