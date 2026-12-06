package com.paylink.paylink.events;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Published by Payment Processing when a payment failed with a confirmed
 * outcome and its hold has been released (FR-22 AC-02).
 */
public record PaymentFailed(
        UUID paymentId,
        UUID customerId,
        String reference,
        BigDecimal amount,
        String reason,
        LocalDateTime occurredAt
) {
}
