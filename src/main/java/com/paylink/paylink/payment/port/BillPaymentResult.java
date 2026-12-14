package com.paylink.paylink.payment.port;

import java.util.Objects;

/** The biller's immediate answer to a payment request. */
public record BillPaymentResult(
        String providerReference,
        BillPaymentStatus status,
        String message
) {

    public BillPaymentResult {
        Objects.requireNonNull(providerReference, "providerReference");
        Objects.requireNonNull(status, "status");
    }
}
