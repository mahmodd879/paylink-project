package com.paylink.paylink.events;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Published by Payment Processing when a payment reaches Completed.
 * Shared contract: Notifications listens to it, nobody calls
 * Notifications directly.
 */
public record PaymentCompleted(
        UUID paymentId,
        UUID customerId,
        String reference,
        BigDecimal amount,
        LocalDateTime occurredAt
) {
}
