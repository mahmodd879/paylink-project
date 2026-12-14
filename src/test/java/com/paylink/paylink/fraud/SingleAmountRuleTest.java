package com.paylink.paylink.fraud;

import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SingleAmountRuleTest {

    private final SingleAmountRule rule =
            new SingleAmountRule(new BigDecimal("5.00"), new BigDecimal("10000.00"));

    private FraudDecision check(String amount) {
        return rule.check(new FraudCheckRequest(
                UUID.randomUUID(),
                null,
                new BillerKey("ELECTRO", "ELECTRICITY"),
                new BigDecimal(amount)));
    }

    @Test
    void amountInsideRangeIsAllowed() {
        assertTrue(check("352.50").allowed());
    }

    @Test
    void minimumAndMaximumAreAllowed() {
        assertTrue(check("5.00").allowed());
        assertTrue(check("10000.00").allowed());
    }

    @Test
    void amountBelowMinimumIsRejectedWithReason() {
        FraudDecision decision = check("4.99");

        assertFalse(decision.allowed());
        assertEquals("Amount is below the minimum of 5.00 EGP", decision.reason());
    }

    @Test
    void amountAboveMaximumIsRejectedWithReason() {
        FraudDecision decision = check("10000.01");

        assertFalse(decision.allowed());
        assertEquals("Amount is above the maximum of 10000.00 EGP", decision.reason());
    }
}