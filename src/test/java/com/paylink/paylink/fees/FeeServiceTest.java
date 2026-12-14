package com.paylink.paylink.fees;

import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FeeBreakdown;
import com.paylink.paylink.payment.port.FeePort;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FeeServiceTest {

    private final BillerKey electro = new BillerKey("ELECTRO", "ELECTRICITY");
    private final BillerKey mobile = new BillerKey("TOPUPNET", "MOBILE");

    private final FeePort feePort = new FeeService(
            Map.of(
                electro, new FixedFeeStrategy(new BigDecimal("2.50")),
                mobile, new PercentageFeeStrategy(new BigDecimal("0.015"), new BigDecimal("1.00"))),
            new BigDecimal("0.40"));

    @Test
    void electricityUsesFixedFee() {
        FeeBreakdown b = feePort.calculateFee(electro, new BigDecimal("350.00"));
        assertEquals(new BigDecimal("2.50"), b.fee());
        assertEquals(new BigDecimal("352.50"), b.total());
    }

    @Test
    void mobileUsesPercentageFee() {
        FeeBreakdown b = feePort.calculateFee(mobile, new BigDecimal("200.00"));
        assertEquals(new BigDecimal("3.00"), b.fee());
        assertEquals(new BigDecimal("203.00"), b.total());
    }

    @Test
    void commissionIsFortyPercentOfFeeNotTotal() {
        FeeBreakdown b = new FeeBreakdown(new BigDecimal("3.00"), new BigDecimal("203.00"));
        assertEquals(new BigDecimal("1.20"), feePort.commission(b));
    }
}