package com.paylink.paylink.payment.adapter.simulated;

import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillerKey;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A deterministic biller so the demo works without external servers. */
class SimulatedBillerPortTest {

    private static final BillerKey ELECTRO =
            new BillerKey("ELECTRO", "ELECTRICITY");

    private final SimulatedBillerPort biller =
            new SimulatedBillerPort();

    private BillInquiryResult inquire(String meter) {
        return biller.inquire(new BillInquiryCommand(
                ELECTRO,
                Map.of("meterNumber", meter)
        ));
    }

    @Test
    void inquire_returnsAPayablePositiveBill() {

        BillInquiryResult result = inquire("M-1");

        assertTrue(result.payable());
        assertTrue(result.billAmount().signum() > 0);
        assertTrue(result.providerReference().startsWith("SIM-"));
    }

    @Test
    void inquire_isDeterministicForTheSameInput() {

        assertEquals(
                inquire("M-1").providerReference(),
                inquire("M-1").providerReference()
        );
        assertEquals(
                inquire("M-1").billAmount(),
                inquire("M-1").billAmount()
        );
    }

    @Test
    void inquire_differentInputsProduceDifferentReferences() {

        assertNotEquals(
                inquire("M-1").providerReference(),
                inquire("M-2").providerReference()
        );
    }

    @Test
    void pay_isAcceptedAndKeepsTheReference() {

        BillPaymentResult result = biller.pay(new BillPaymentCommand(
                "SIM-1",
                ELECTRO,
                new java.math.BigDecimal("350.00"),
                "PAY-1"
        ));

        assertEquals(BillPaymentStatus.SUCCESS, result.status());
        assertEquals("SIM-1", result.providerReference());
    }

    @Test
    void queryStatus_confirmsThePayment() {

        assertEquals(
                BillPaymentStatus.SUCCESS,
                biller.queryStatus("SIM-1")
        );
    }
}
