package com.paylink.paylink.payment.adapter.simulated;

import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillerKey;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A deterministic biller so the demo works without external servers. */
class SimulatedBillerPortTest {

    private static final BillerKey ELECTRO =
            new BillerKey("ELECTRO", "ELECTRICITY");
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-10T10:00:00Z"),
            ZoneOffset.UTC
    );

    private final SimulatedBillerPort biller =
            new SimulatedBillerPort(CLOCK);

    private BillInquiryResult inquire(String meter) {
        return biller.inquire(new BillInquiryCommand(
                ELECTRO,
                Map.of("meterNumber", meter)
        ));
    }

    private BillInquiryResult inquireWithDemo(String demo) {
        return biller.inquire(new BillInquiryCommand(
                ELECTRO,
                Map.of("meterNumber", "123", "demo", demo)
        ));
    }

    private BillPaymentResult pay(String providerReference) {
        return biller.pay(new BillPaymentCommand(
                providerReference,
                ELECTRO,
                new BigDecimal("150.00"),
                "PAY-1"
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
                new BigDecimal("350.00"),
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

    @Test
    void inquire_refuseDemo_marksTheReferenceForRefusal() {

        BillInquiryResult result = inquireWithDemo("REFUSE");

        assertTrue(result.payable());
        assertTrue(result.providerReference().startsWith("SIM-REFUSE-"));
    }

    @Test
    void inquire_unknownDemo_marksTheReferenceForUnknown() {

        BillInquiryResult result = inquireWithDemo("UNKNOWN");

        assertTrue(result.payable());
        assertTrue(result.providerReference().startsWith("SIM-UNKNOWN-"));
    }

    @Test
    void pay_refuseReference_isRefused() {

        BillPaymentResult result = pay("SIM-REFUSE-ELECTRICITY-1");

        assertEquals(BillPaymentStatus.REFUSED, result.status());
    }

    @Test
    void pay_unknownReference_staysUnknown() {

        BillPaymentResult result = pay("SIM-UNKNOWN-ELECTRICITY-1");

        assertEquals(BillPaymentStatus.UNKNOWN, result.status());
    }

    @Test
    void pay_normalReference_succeeds() {

        BillPaymentResult result = pay("SIM-ELECTRICITY-1");

        assertEquals(BillPaymentStatus.SUCCESS, result.status());
    }

    @Test
    void queryStatus_refusedReference_isRefused() {

        assertEquals(
                BillPaymentStatus.REFUSED,
                biller.queryStatus("SIM-REFUSE-ELECTRICITY-1")
        );
    }

    @Test
    void queryStatus_unknownReference_isResolvedToSuccess() {

        assertEquals(
                BillPaymentStatus.SUCCESS,
                biller.queryStatus("SIM-UNKNOWN-ELECTRICITY-1")
        );
    }
}
