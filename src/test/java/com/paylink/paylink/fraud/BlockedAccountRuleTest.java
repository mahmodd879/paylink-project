package com.paylink.paylink.fraud;

import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockedAccountRuleTest {

    private final Set<UUID> blocked = new HashSet<>();
    private final BlockedAccountRule rule = new BlockedAccountRule(blocked::contains);

    private FraudDecision check(UUID customerId) {
        return rule.check(new FraudCheckRequest(
                customerId,
                null,
                new BillerKey("ELECTRO", "ELECTRICITY"),
                new BigDecimal("100.00")));
    }

    @Test
    void activeAccountIsAllowed() {
        assertTrue(check(UUID.randomUUID()).allowed());
    }

    @Test
    void blockedAccountIsRejectedWithReason() {
        UUID customer = UUID.randomUUID();
        blocked.add(customer);

        FraudDecision decision = check(customer);

        assertFalse(decision.allowed());
        assertEquals("Account is blocked", decision.reason());
    }
}