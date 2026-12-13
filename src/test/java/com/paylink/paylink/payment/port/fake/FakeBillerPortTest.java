package com.paylink.paylink.payment.port.fake;

import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillStatusQuery;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerTimeoutException;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FakeBillerPortTest {

    private final BillerKey biller = new BillerKey("ELECTRO", "ELECTRICITY");

    @Test
    void inquire_returnsConfiguredResultAndRecordsTheCommand() {

        BillInquiryResult result = new BillInquiryResult(
                "PROV-1",
                biller,
                new BigDecimal("200.00"),
                "Mariam",
                LocalDateTime.now().plusDays(7)
        );

        FakeBillerPort billerPort = new FakeBillerPort();
        billerPort.respondToInquiryWith(result);

        BillInquiryCommand command = new BillInquiryCommand(
                biller,
                Map.of("meter", "123")
        );

        assertEquals(result, billerPort.inquire(command));
        assertEquals(1, billerPort.inquiries().size());
        assertEquals(command, billerPort.inquiries().get(0));
    }

    @Test
    void inquire_throwsConfiguredFailure() {

        FakeBillerPort billerPort = new FakeBillerPort();
        billerPort.failInquiryWith(new BillerTimeoutException("timeout"));

        assertThrows(
                BillerTimeoutException.class,
                () -> billerPort.inquire(new BillInquiryCommand(
                        biller,
                        Map.of("meter", "123")
                ))
        );
    }

    @Test
    void pay_returnsConfiguredStatusAndRecordsTheCommand() {

        BillPaymentResult result = new BillPaymentResult(
                "PROV-1",
                BillPaymentStatus.SUCCESS,
                "paid"
        );

        FakeBillerPort billerPort = new FakeBillerPort();
        billerPort.respondToPaymentWith(result);

        BillPaymentCommand command = new BillPaymentCommand(
                "PROV-1",
                biller,
                new BigDecimal("200.00"),
                "PAY-1"
        );

        assertEquals(result, billerPort.pay(command));
        assertEquals(1, billerPort.payments().size());
        assertEquals(command, billerPort.payments().get(0));
    }

    @Test
    void pay_canReturnUnknownForTimeoutScenarios() {

        FakeBillerPort billerPort = new FakeBillerPort();
        billerPort.respondToPaymentWith(new BillPaymentResult(
                "PROV-1",
                BillPaymentStatus.UNKNOWN,
                "no answer"
        ));

        BillPaymentResult result = billerPort.pay(new BillPaymentCommand(
                "PROV-1",
                biller,
                new BigDecimal("200.00"),
                "PAY-1"
        ));

        assertEquals(BillPaymentStatus.UNKNOWN, result.status());
    }

    @Test
    void queryStatus_returnsConfiguredStatusAndRecordsTheReference() {

        FakeBillerPort billerPort = new FakeBillerPort();
        billerPort.respondToStatusWith(BillPaymentStatus.SUCCESS);

        BillStatusQuery query = new BillStatusQuery("ELECTRO", "PAY-1");

        assertEquals(
                BillPaymentStatus.SUCCESS,
                billerPort.queryStatus(query)
        );
        assertEquals(1, billerPort.statusQueries().size());
        assertEquals(query, billerPort.statusQueries().get(0));
    }
}
