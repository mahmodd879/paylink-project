package com.paylink.paylink.payment.port;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/** The facts a fraud check needs to reach a decision (FR-9). */
public record FraudCheckRequest(
        UUID customerId,
        UUID agentId,
        BillerKey biller,
        BigDecimal amount
) {

    public FraudCheckRequest {
        Objects.requireNonNull(customerId, "customerId");
        Objects.requireNonNull(biller, "biller");
        Objects.requireNonNull(amount, "amount");
    }
}
