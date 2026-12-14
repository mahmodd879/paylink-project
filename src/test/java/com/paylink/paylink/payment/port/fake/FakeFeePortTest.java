package com.paylink.paylink.payment.port.fake;

import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FeeBreakdown;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FakeFeePortTest {

    private final BillerKey biller = new BillerKey("ELECTRO", "ELECTRICITY");

    @Test
    void calculateFee_addsTheConfiguredFeeToTheAmount() {

        FakeFeePort feePort = new FakeFeePort()
                .withFee(new BigDecimal("5.00"));

        FeeBreakdown breakdown = feePort.calculateFee(
                biller,
                new BigDecimal("200.00")
        );

        assertEquals(0, new BigDecimal("5.00")
                .compareTo(breakdown.fee()));
        assertEquals(0, new BigDecimal("205.00")
                .compareTo(breakdown.total()));
    }

    @Test
    void commission_isFortyPercentOfTheFeeByDefault() {

        FakeFeePort feePort = new FakeFeePort();

        BigDecimal commission = feePort.commission(
                new FeeBreakdown(
                        new BigDecimal("10.00"),
                        new BigDecimal("210.00")
                )
        );

        assertEquals(0, new BigDecimal("4.00")
                .compareTo(commission));
    }

    @Test
    void commission_usesTheConfiguredRate() {

        FakeFeePort feePort = new FakeFeePort()
                .withCommissionRate(new BigDecimal("0.50"));

        BigDecimal commission = feePort.commission(
                new FeeBreakdown(
                        new BigDecimal("10.00"),
                        new BigDecimal("210.00")
                )
        );

        assertEquals(0, new BigDecimal("5.00")
                .compareTo(commission));
    }
}
