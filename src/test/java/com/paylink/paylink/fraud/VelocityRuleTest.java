package com.paylink.paylink.fraud;

import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;
import com.paylink.paylink.payment.port.PaymentHistoryPort;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VelocityRuleTest {

    private static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");

    private final UUID customer = UUID.randomUUID();
    private int recentPayments = 0;
    private Instant countedSince;
    private UUID blockedCustomer;
    private Instant blockedUntil;

    private final PaymentHistoryPort history = new PaymentHistoryPort() {
        @Override
        public BigDecimal sumToday(UUID customerId) {
            return BigDecimal.ZERO;
        }

        @Override
        public int countSince(UUID customerId, Instant since) {
            countedSince = since;
            return recentPayments;
        }
    };

    private final VelocityRule rule = new VelocityRule(
            history,
            (id, until) -> {
                blockedCustomer = id;
                blockedUntil = until;
            },
            Clock.fixed(NOW, ZoneOffset.UTC),
            5,
            Duration.ofSeconds(60),
            Duration.ofMinutes(10));

    private FraudDecision check() {
        return rule.check(new FraudCheckRequest(
                customer,
                null,
                new BillerKey("ELECTRO", "ELECTRICITY"),
                new BigDecimal("100.00")));
    }

    @Test
    void fivePaymentsInTheWindowAreStillAllowed() {
        recentPayments = 5;

        assertTrue(check().allowed());
        assertNull(blockedCustomer);
    }

    @Test
    void sixthPaymentIsRejectedWithReason() {
        recentPayments = 6;

        FraudDecision decision = check();

        assertFalse(decision.allowed());
        assertEquals("Too many payments in a short time. Try again in 10 minutes", decision.reason());
    }

    @Test
    void exceedingTheLimitBlocksTheAccountForTenMinutes() {
        recentPayments = 6;

        check();

        assertEquals(customer, blockedCustomer);
        assertEquals(NOW.plus(Duration.ofMinutes(10)), blockedUntil);
    }

    @Test
    void onlyThePast60SecondsAreCounted() {
        recentPayments = 0;

        check();

        assertEquals(NOW.minusSeconds(60), countedSince);
    }
}