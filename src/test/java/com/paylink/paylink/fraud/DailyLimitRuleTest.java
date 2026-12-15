package com.paylink.paylink.fraud;

import com.paylink.paylink.account.VerificationLevel;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;
import com.paylink.paylink.payment.port.PaymentHistoryPort;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DailyLimitRuleTest {

    private final UUID customer = UUID.randomUUID();
    private VerificationLevel level = VerificationLevel.BASIC;
    private BigDecimal spentToday = BigDecimal.ZERO;

    private final PaymentHistoryPort history = new PaymentHistoryPort() {
        @Override
        public BigDecimal sumToday(UUID customerId) {
            return spentToday;
        }

        @Override
        public int countSince(UUID customerId, Instant since) {
            return 0;
        }
    };

    private final DailyLimitRule rule = new DailyLimitRule(
            id -> level,
            history,
            new BigDecimal("5000.00"),
            new BigDecimal("30000.00"));

    private FraudDecision check(String amount) {
        return rule.check(new FraudCheckRequest(
                customer,
                null,
                new BillerKey("ELECTRO", "ELECTRICITY"),
                new BigDecimal(amount)));
    }

    @Test
    void basicCustomerWithinLimitIsAllowed() {
        spentToday = new BigDecimal("1000.00");

        assertTrue(check("352.50").allowed());
    }

    @Test
    void basicCustomerReachingExactlyTheLimitIsAllowed() {
        spentToday = new BigDecimal("4000.00");

        assertTrue(check("1000.00").allowed());
    }

    @Test
    void basicCustomerExceedingTheLimitIsRejectedWithReason() {
        spentToday = new BigDecimal("4900.00");

        FraudDecision decision = check("100.01");

        assertFalse(decision.allowed());
        assertEquals("Daily limit of 5000.00 EGP exceeded", decision.reason());
    }

    @Test
    void verifiedCustomerHasAHigherLimit() {
        level = VerificationLevel.VERIFIED;
        spentToday = new BigDecimal("20000.00");

        assertTrue(check("5000.00").allowed());
    }

    @Test
    void verifiedCustomerExceedingTheLimitIsRejected() {
        level = VerificationLevel.VERIFIED;
        spentToday = new BigDecimal("29900.00");

        FraudDecision decision = check("100.01");

        assertFalse(decision.allowed());
        assertEquals("Daily limit of 30000.00 EGP exceeded", decision.reason());
    }
}