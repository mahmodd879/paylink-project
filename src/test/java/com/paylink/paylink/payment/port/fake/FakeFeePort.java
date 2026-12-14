package com.paylink.paylink.payment.port.fake;

import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FeeBreakdown;
import com.paylink.paylink.payment.port.FeePort;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Deterministic fee calculator used by payment tests. */
public class FakeFeePort implements FeePort {

    private static final BigDecimal DEFAULT_COMMISSION_RATE =
            new BigDecimal("0.40");

    private BigDecimal fee = BigDecimal.ZERO;
    private BigDecimal commissionRate = DEFAULT_COMMISSION_RATE;
    private RuntimeException failure;

    public FakeFeePort withFee(BigDecimal fee) {
        this.fee = fee;
        return this;
    }

    public FakeFeePort withCommissionRate(BigDecimal rate) {
        this.commissionRate = rate;
        return this;
    }

    public FakeFeePort failWith(RuntimeException failure) {
        this.failure = failure;
        return this;
    }

    @Override
    public FeeBreakdown calculateFee(BillerKey biller, BigDecimal amount) {
        if (failure != null) {
            throw failure;
        }

        return new FeeBreakdown(fee, amount.add(fee));
    }

    @Override
    public BigDecimal commission(FeeBreakdown feeBreakdown) {
        return feeBreakdown.fee()
                .multiply(commissionRate)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
