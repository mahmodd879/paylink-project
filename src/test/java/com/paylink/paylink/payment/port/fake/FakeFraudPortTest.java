package com.paylink.paylink.payment.port.fake;

import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;
import com.paylink.paylink.payment.port.FraudOutcome;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FakeFraudPortTest {

    private FraudCheckRequest request() {
        return new FraudCheckRequest(
                UUID.randomUUID(),
                null,
                new BillerKey("ELECTRO", "ELECTRICITY"),
                new BigDecimal("200.00")
        );
    }

    @Test
    void check_allowsByDefaultAndRecordsTheRequest() {

        FakeFraudPort fraud = new FakeFraudPort();
        FraudCheckRequest request = request();

        FraudDecision decision = fraud.check(request);

        assertTrue(decision.allowed());
        assertEquals(FraudOutcome.ALLOW, decision.outcome());
        assertEquals(1, fraud.requests().size());
        assertEquals(request, fraud.requests().get(0));
    }

    @Test
    void reject_returnsRejectWithTheReason() {

        FakeFraudPort fraud = new FakeFraudPort()
                .reject("velocity limit");

        FraudDecision decision = fraud.check(request());

        assertFalse(decision.allowed());
        assertEquals(FraudOutcome.REJECT, decision.outcome());
        assertEquals("velocity limit", decision.reason());
    }

    @Test
    void allow_afterReject_resetsTheDecision() {

        FakeFraudPort fraud = new FakeFraudPort()
                .reject("velocity limit")
                .allow();

        assertTrue(fraud.check(request()).allowed());
    }
}
