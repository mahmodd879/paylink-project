package com.paylink.paylink.fraud;

import com.paylink.paylink.account.VerificationLevel;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;
import com.paylink.paylink.payment.port.FraudPort;
import com.paylink.paylink.payment.port.PaymentHistoryPort;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FraudConfigurationTest {

    private final PaymentHistoryPort history = new PaymentHistoryPort() {
        @Override
        public BigDecimal sumToday(UUID customerId) {
            return BigDecimal.ZERO;
        }

        @Override
        public int countSince(UUID customerId, Instant since) {
            return 1;
        }
    };

    private FraudPort port(boolean blocked) {
        return new FraudConfiguration().fraudPort(
                id -> blocked,
                id -> VerificationLevel.BASIC,
                history,
                (id, until) -> { },
                Clock.systemUTC());
    }

    private FraudCheckRequest request(String amount) {
        return new FraudCheckRequest(
                UUID.randomUUID(), null,
                new BillerKey("ELECTRO", "ELECTRICITY"),
                new BigDecimal(amount));
    }

    @Test
    void buildsTheRealFraudChain() {
        assertInstanceOf(FraudService.class, port(false));
    }

    @Test
    void blockedAccountIsRejectedFirst() {
        FraudDecision decision = port(true).check(request("100.00"));

        assertFalse(decision.allowed());
        assertEquals("Account is blocked", decision.reason());
    }

    @Test
    void amountBelowTheMinimumIsRejected() {
        assertFalse(port(false).check(request("4.00")).allowed());
    }

    @Test
    void normalPaymentIsAllowed() {
        assertTrue(port(false).check(request("352.50")).allowed());
    }
}