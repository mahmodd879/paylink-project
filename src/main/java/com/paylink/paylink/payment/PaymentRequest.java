package com.paylink.paylink.payment;

import com.paylink.paylink.payment.port.BillerKey;

import java.util.Objects;
import java.util.UUID;

/**
 * The customer's request to pay a saved bill inquiry (FR-9). The amount comes
 * from the inquiry, not from the client, so it cannot be tampered with.
 */
public record PaymentRequest(
        UUID customerId,
        UUID walletId,
        UUID agentId,
        UUID inquiryId,
        BillerKey biller,
        String idempotencyKey
) {

    public PaymentRequest {
        Objects.requireNonNull(customerId, "customerId");
        Objects.requireNonNull(walletId, "walletId");
        Objects.requireNonNull(inquiryId, "inquiryId");
        Objects.requireNonNull(biller, "biller");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");

        if (idempotencyKey.isBlank()) {
            throw new IllegalArgumentException(
                    "Idempotency key cannot be blank"
            );
        }
    }
}
