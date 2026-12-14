package com.paylink.paylink.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * The HTTP body of a payment request (FR-9). The idempotency key travels in
 * the {@code Idempotency-Key} header, and the amount comes from the inquiry.
 */
public record CreatePaymentRequest(
        @NotNull UUID customerId,
        @NotNull UUID walletId,
        UUID agentId,
        @NotNull UUID inquiryId,
        @NotBlank @Size(max = 40) String billerCode,
        @NotBlank @Size(max = 40) String serviceCode
) {
}
