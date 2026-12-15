package com.paylink.paylink.fraud;

import com.paylink.paylink.payment.port.FraudPort;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class FraudConfigurationTest {

    @Test
    void fraudPortIsBackedByTheRealChain() {
        FraudPort port = new FraudConfiguration().fraudService(
                id -> false,
                id -> com.paylink.paylink.account.VerificationLevel.BASIC,
                new com.paylink.paylink.payment.port.PaymentHistoryPort() {
                    public java.math.BigDecimal sumToday(java.util.UUID c) { return java.math.BigDecimal.ZERO; }
                    public int countSince(java.util.UUID c, java.time.Instant s) { return 0; }
                },
                (id, until) -> { },
                java.time.Clock.systemUTC());

        assertInstanceOf(FraudService.class, port);
    }
}