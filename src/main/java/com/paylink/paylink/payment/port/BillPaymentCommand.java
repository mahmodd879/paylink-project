package com.paylink.paylink.payment.port;

import java.math.BigDecimal;
import java.util.Objects;

/** A payment instruction sent to a biller (FR-9). */
public record BillPaymentCommand(
        String providerReference,
        BillerKey biller,
        BigDecimal amount,
        String paymentReference
) {

    public BillPaymentCommand {
        Objects.requireNonNull(providerReference, "providerReference");
        Objects.requireNonNull(biller, "biller");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(paymentReference, "paymentReference");

        if (amount.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Payment amount must be positive"
            );
        }
    }
}
