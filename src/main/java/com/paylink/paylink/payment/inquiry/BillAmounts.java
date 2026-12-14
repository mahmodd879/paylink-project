package com.paylink.paylink.payment.inquiry;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** The bill amount, the service fee and the total the customer pays. */
public record BillAmounts(
        BigDecimal billAmount,
        BigDecimal serviceFee,
        BigDecimal totalAmount
) {

    public BillAmounts {
        billAmount = normalized(billAmount, "Bill amount");
        serviceFee = normalized(serviceFee, "Service fee");
        totalAmount = normalized(totalAmount, "Total amount");

        if (billAmount.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Bill amount must be positive"
            );
        }

        if (serviceFee.signum() < 0) {
            throw new IllegalArgumentException(
                    "Service fee cannot be negative"
            );
        }

        if (billAmount.add(serviceFee).compareTo(totalAmount) != 0) {
            throw new IllegalArgumentException(
                    "Total must equal bill amount plus service fee"
            );
        }
    }

    private static BigDecimal normalized(BigDecimal value, String label) {
        Objects.requireNonNull(value, label);

        BigDecimal scaled;
        try {
            scaled = value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException(
                    label + " cannot have more than 2 decimal places",
                    exception
            );
        }

        if (scaled.precision() > 19) {
            throw new IllegalArgumentException(
                    label + " exceeds NUMERIC(19,2)"
            );
        }

        return scaled;
    }
}
