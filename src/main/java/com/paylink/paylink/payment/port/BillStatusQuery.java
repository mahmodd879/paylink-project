package com.paylink.paylink.payment.port;

import java.util.Objects;

/**
 * Identifies one status question to a biller.
 *
 * <p>The payment reference is not enough: each biller has its own status
 * endpoint, so the adapter must be picked before the call. Keeping both
 * values together avoids the stringly-typed reference the earlier port used.
 * </p>
 */
public record BillStatusQuery(
        String billerCode,
        String paymentReference
) {

    public BillStatusQuery {
        Objects.requireNonNull(billerCode, "billerCode");
        Objects.requireNonNull(paymentReference, "paymentReference");

        if (billerCode.isBlank() || paymentReference.isBlank()) {
            throw new IllegalArgumentException(
                    "Biller code and payment reference cannot be blank"
            );
        }
    }
}
