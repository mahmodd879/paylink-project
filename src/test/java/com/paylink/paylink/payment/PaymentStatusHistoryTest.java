package com.paylink.paylink.payment;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PaymentStatusHistoryTest {

    @Test
    void storesOneTransition() {

        UUID paymentId = UUID.randomUUID();
        LocalDateTime at = LocalDateTime.of(2026, 12, 10, 10, 0);

        PaymentStatusHistory history = new PaymentStatusHistory(
                UUID.randomUUID(),
                paymentId,
                PaymentState.INITIATED,
                PaymentState.FUNDS_HELD,
                "Funds held",
                "SYSTEM",
                at
        );

        assertEquals(paymentId, history.getPaymentId());
        assertEquals(PaymentState.INITIATED, history.getFromStatus());
        assertEquals(PaymentState.FUNDS_HELD, history.getToStatus());
        assertEquals("Funds held", history.getReason());
        assertEquals("SYSTEM", history.getChangedBy());
        assertEquals(at, history.getCreatedAt());
    }

    @Test
    void firstEntryHasNoPreviousState() {

        PaymentStatusHistory history = new PaymentStatusHistory(
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                PaymentState.INITIATED,
                "Payment initiated",
                "SYSTEM",
                LocalDateTime.of(2026, 12, 10, 10, 0)
        );

        assertNull(history.getFromStatus());
    }
}
