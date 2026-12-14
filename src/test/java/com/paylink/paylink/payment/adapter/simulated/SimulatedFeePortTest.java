package com.paylink.paylink.payment.adapter.simulated;

import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FeeBreakdown;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Implements the FR-16 fee rules for the demo. */
class SimulatedFeePortTest {

    private final SimulatedFeePort feePort = new SimulatedFeePort();

    @Test
    void electricity_hasAFixedFeeOfTwoAndAHalf() {

        FeeBreakdown fee = feePort.calculateFee(
                new BillerKey("ELECTRO", "ELECTRICITY"),
                new BigDecimal("350.00")
        );

        assertEquals(0, new BigDecimal("2.50").compareTo(fee.fee()));
        assertEquals(0, new BigDecimal("352.50").compareTo(fee.total()));
    }

    @Test
    void water_hasAFixedFeeOfTwoAndAHalf() {

        FeeBreakdown fee = feePort.calculateFee(
                new BillerKey("AQUA", "WATER"),
                new BigDecimal("100.00")
        );

        assertEquals(0, new BigDecimal("2.50").compareTo(fee.fee()));
    }

    @Test
    void mobile_chargesOnePointFivePercent() {

        FeeBreakdown fee = feePort.calculateFee(
                new BillerKey("TOPUPNET", "MOBILE"),
                new BigDecimal("200.00")
        );

        assertEquals(0, new BigDecimal("3.00").compareTo(fee.fee()));
    }

    @Test
    void mobile_neverChargesLessThanOnePound() {

        FeeBreakdown fee = feePort.calculateFee(
                new BillerKey("TOPUPNET", "MOBILE"),
                new BigDecimal("10.00")
        );

        assertEquals(0, new BigDecimal("1.00").compareTo(fee.fee()));
    }

    @Test
    void internet_chargesTwoUpToTwoHundred() {

        FeeBreakdown fee = feePort.calculateFee(
                new BillerKey("NETCO", "INTERNET"),
                new BigDecimal("200.00")
        );

        assertEquals(0, new BigDecimal("2.00").compareTo(fee.fee()));
    }

    @Test
    void internet_chargesFourAboveTwoHundred() {

        FeeBreakdown fee = feePort.calculateFee(
                new BillerKey("NETCO", "INTERNET"),
                new BigDecimal("200.01")
        );

        assertEquals(0, new BigDecimal("4.00").compareTo(fee.fee()));
    }

    @Test
    void commission_isFortyPercentOfTheFee() {

        BigDecimal commission = feePort.commission(
                new FeeBreakdown(
                        new BigDecimal("2.50"),
                        new BigDecimal("352.50")
                )
        );

        assertEquals(0, new BigDecimal("1.00").compareTo(commission));
    }

    @Test
    void unknownBiller_hasNoFeeRule() {

        assertThrows(
                IllegalArgumentException.class,
                () -> feePort.calculateFee(
                        new BillerKey("UNKNOWN", "SERVICE"),
                        new BigDecimal("100.00")
                )
        );
    }
}
