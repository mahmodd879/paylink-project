package com.paylink.paylink.payment.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.paylink.paylink.payment.Payment;
import com.paylink.paylink.payment.PaymentRepository;
import com.paylink.paylink.payment.PaymentState;
import com.paylink.paylink.payment.inquiry.BillInquiry;
import com.paylink.paylink.payment.inquiry.BillInquiryRepository;
import com.paylink.paylink.payment.port.PaymentReconciliationPort
        .PaymentReconciliationView;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentReconciliationAdapterTest {

    @Test
    void returnsPaymentWithBillerCodeByPaymentReference() {
        UUID paymentId = UUID.fromString(
                "00000000-0000-0000-0000-000000000010"
        );
        UUID inquiryId = UUID.fromString(
                "00000000-0000-0000-0000-000000000020"
        );
        String paymentReference = "PAY-FAILED-001";

        Payment payment = mock(Payment.class);
        when(payment.getPaymentId()).thenReturn(paymentId);
        when(payment.getReference()).thenReturn(paymentReference);
        when(payment.getBillInquiryId()).thenReturn(inquiryId);
        when(payment.getBillAmount()).thenReturn(
                new BigDecimal("352.50")
        );
        when(payment.getState()).thenReturn(PaymentState.FAILED);

        BillInquiry inquiry = mock(BillInquiry.class);
        when(inquiry.getBillerCode()).thenReturn("ELEC-01");

        PaymentRepository paymentRepository =
                mock(PaymentRepository.class);
        when(paymentRepository.findByReference(paymentReference))
                .thenReturn(Optional.of(payment));

        BillInquiryRepository inquiryRepository =
                mock(BillInquiryRepository.class);
        when(inquiryRepository.findById(inquiryId))
                .thenReturn(Optional.of(inquiry));

        PaymentReconciliationAdapter adapter =
                new PaymentReconciliationAdapter(
                        paymentRepository,
                        inquiryRepository
                );

        PaymentReconciliationView result =
                adapter.findByPaymentReference(paymentReference)
                        .orElseThrow();

        assertEquals(paymentId, result.paymentId());
        assertEquals(paymentReference, result.paymentReference());
        assertEquals("ELEC-01", result.billerCode());
        assertEquals(
                0,
                result.billAmount().compareTo(new BigDecimal("352.50"))
        );
        assertEquals("FAILED", result.paymentStatus());
    }
}