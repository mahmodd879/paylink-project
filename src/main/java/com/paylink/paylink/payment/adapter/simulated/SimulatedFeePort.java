package com.paylink.paylink.payment.adapter.simulated;

import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FeeBreakdown;
import com.paylink.paylink.payment.port.FeePort;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Objects;

/**
 * Implements the FR-16 fee rules for the demo. Nada's Strategy-based fee
 * module will replace this bean, but the port contract stays the same.
 */
public class SimulatedFeePort implements FeePort {

    private static final BigDecimal FIXED_FEE =
            new BigDecimal("2.50");
    private static final BigDecimal MOBILE_RATE =
            new BigDecimal("0.015");
    private static final BigDecimal MOBILE_MINIMUM =
            new BigDecimal("1.00");
    private static final BigDecimal INTERNET_THRESHOLD =
            new BigDecimal("200.00");
    private static final BigDecimal INTERNET_LOW_FEE =
            new BigDecimal("2.00");
    private static final BigDecimal INTERNET_HIGH_FEE =
            new BigDecimal("4.00");
    private static final BigDecimal COMMISSION_RATE =
            new BigDecimal("0.40");
    private static final int MONEY_SCALE = 2;

    @Override
    public FeeBreakdown calculateFee(BillerKey biller, BigDecimal amount) {
        Objects.requireNonNull(biller, "biller");
        Objects.requireNonNull(amount, "amount");

        if (amount.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Bill amount must be positive"
            );
        }

        BigDecimal fee = switch (
                biller.billerCode().toUpperCase(Locale.ROOT)) {
            case "ELECTRO", "AQUA" -> FIXED_FEE;
            case "TOPUPNET" -> mobileFee(amount);
            case "NETCO" -> internetFee(amount);
            default -> throw new IllegalArgumentException(
                    "No fee rule for biller " + biller.billerCode()
            );
        };

        BigDecimal roundedFee = fee.setScale(
                MONEY_SCALE,
                RoundingMode.HALF_UP
        );

        return new FeeBreakdown(
                roundedFee,
                amount.add(roundedFee).setScale(
                        MONEY_SCALE,
                        RoundingMode.HALF_UP
                )
        );
    }

    @Override
    public BigDecimal commission(FeeBreakdown fee) {
        Objects.requireNonNull(fee, "fee");

        return fee.fee()
                .multiply(COMMISSION_RATE)
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal mobileFee(BigDecimal amount) {
        return amount.multiply(MOBILE_RATE).max(MOBILE_MINIMUM);
    }

    private BigDecimal internetFee(BigDecimal amount) {
        return amount.compareTo(INTERNET_THRESHOLD) <= 0
                ? INTERNET_LOW_FEE
                : INTERNET_HIGH_FEE;
    }
}
