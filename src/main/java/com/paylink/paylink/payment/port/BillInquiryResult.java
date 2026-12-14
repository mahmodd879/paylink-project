package com.paylink.paylink.payment.port;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/** The biller's answer to a bill inquiry. */
public record BillInquiryResult(
        String providerReference,
        BillerKey biller,
        BigDecimal billAmount,
        String customerName,
        LocalDateTime dueDate
) {

    public BillInquiryResult {
        Objects.requireNonNull(providerReference, "providerReference");
        Objects.requireNonNull(biller, "biller");
        Objects.requireNonNull(billAmount, "billAmount");

        if (billAmount.signum() < 0) {
            throw new IllegalArgumentException(
                    "Bill amount cannot be negative"
            );
        }
    }

    /** Returns true when there is an outstanding bill to pay. */
    public boolean payable() {
        return billAmount.signum() > 0;
    }
}
