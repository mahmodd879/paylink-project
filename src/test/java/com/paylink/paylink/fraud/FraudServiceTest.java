package com.paylink.paylink.fraud;

import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FraudServiceTest {

    private final List<String> calls = new ArrayList<>();

    private FraudRule rule(String name, FraudDecision decision) {
        return request -> {
            calls.add(name);
            return decision;
        };
    }

    private FraudCheckRequest request() {
        return new FraudCheckRequest(
                UUID.randomUUID(),
                null,
                new BillerKey("ELECTRO", "ELECTRICITY"),
                new BigDecimal("100.00"));
    }

    @Test
    void allowsWhenEveryRuleAllows() {
        FraudService service = new FraudService(List.of(
                rule("A", FraudDecision.allow()),
                rule("B", FraudDecision.allow())));

        assertTrue(service.check(request()).allowed());
        assertEquals(List.of("A", "B"), calls);
    }

    @Test
    void firstRejectionStopsTheChainAndKeepsItsReason() {
        FraudService service = new FraudService(List.of(
                rule("A", FraudDecision.allow()),
                rule("B", FraudDecision.reject("blocked")),
                rule("C", FraudDecision.allow())));

        FraudDecision decision = service.check(request());

        assertFalse(decision.allowed());
        assertEquals("blocked", decision.reason());
        assertEquals(List.of("A", "B"), calls);
    }

    @Test
    void ruleFailureFailsClosed() {
        FraudRule broken = request -> {
            throw new IllegalStateException("db down");
        };
        FraudService service = new FraudService(List.of(broken));

        FraudDecision decision = service.check(request());

        assertFalse(decision.allowed());
        assertEquals("Unable to verify the payment, please try again later", decision.reason());
    }
}