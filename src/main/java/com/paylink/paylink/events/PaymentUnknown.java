package com.paylink.paylink.events;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Published by Payment Processing when a payment becomes UNKNOWN because the
 * biller did not confirm the outcome in time (FR-13, FR-14).
 *
 * <p>The funds stay held: this event only tells Notifications that the payment
 * is still being processed. Its final outcome arrives later as
 * {@link PaymentCompleted} or {@link PaymentFailed}.</p>
 */
public record PaymentUnknown(
        UUID paymentId,
        UUID customerId,
        String reference,
        BigDecimal amount,
        String reason,
        LocalDateTime occurredAt
) {
}
