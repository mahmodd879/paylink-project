package com.paylink.paylink.payment.port;

import java.math.BigDecimal;
import java.util.Objects;

/** The service fee and the total the customer must pay. */
public record FeeBreakdown(
        BigDecimal fee,
        BigDecimal total
) {

    public FeeBreakdown {
        Objects.requireNonNull(fee, "fee");
        Objects.requireNonNull(total, "total");

        if (fee.signum() < 0 || total.signum() < 0) {
            throw new IllegalArgumentException(
                    "Fee and total cannot be negative"
            );
        }
    }
}
