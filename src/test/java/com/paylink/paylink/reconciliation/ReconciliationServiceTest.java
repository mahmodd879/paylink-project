package com.paylink.paylink.reconciliation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.paylink.paylink.payment.port.PaymentReconciliationPort;
import com.paylink.paylink.payment.port.PaymentReconciliationPort
        .PaymentReconciliationView;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.paylink.paylink.payment.Payment;
import com.paylink.paylink.payment.PaymentRepository;
import com.paylink.paylink.payment.PaymentState;
import com.paylink.paylink.payment.adapter.PaymentReconciliationAdapter;
import com.paylink.paylink.payment.inquiry.BillAmounts;
import com.paylink.paylink.payment.inquiry.BillInquiry;
import com.paylink.paylink.payment.inquiry.BillInquiryRepository;
import java.time.LocalDateTime;

class ReconciliationServiceTest {

    @Test
    void failedPaymentFoundByReferenceRequiresManualReview() {
        PaymentReconciliationView payment =
                new PaymentReconciliationView(
                        UUID.fromString(
                                "00000000-0000-0000-0000-000000000001"
                        ),
                        "PAY-FAILED-001",
                        "ELEC-01",
                        new BigDecimal("352.50"),
                        "FAILED"
                );

        PaymentReconciliationPort paymentPort = reference ->
                Optional.of(payment);

        SettlementRecord settlement = new SettlementRecord(
                "PAY-FAILED-001",
                "ELEC-01",
                new BigDecimal("352.50")
        );

        List<ReconciliationItem> items =
                new ReconciliationService(paymentPort)
                        .reconcile(List.of(settlement));

        assertEquals(1, items.size());
        assertEquals(
                ReconciliationDifferenceType.STATUS_MISMATCH,
                items.get(0).differenceType()
        );
        assertTrue(items.get(0).requiresManualReview());
    }
    @Test
void settlementRecordWithoutPaylinkPaymentIsMarkedMissingAtPaylink() {
    PaymentReconciliationPort paymentPort = reference ->
            Optional.empty();

    SettlementRecord settlement = new SettlementRecord(
            "PAY-MISSING-001",
            "ELEC-01",
            new BigDecimal("100.00")
    );

    List<ReconciliationItem> items =
            new ReconciliationService(paymentPort)
                    .reconcile(List.of(settlement));

    assertEquals(1, items.size());
    assertNull(items.get(0).paymentId());
    assertEquals(
            "PAY-MISSING-001",
            items.get(0).paymentReference()
    );
    assertEquals(
            ReconciliationDifferenceType.MISSING_AT_PAYLINK,
            items.get(0).differenceType()
    );
    assertTrue(items.get(0).requiresManualReview());
}
@Test
void reconcilingFailedPaymentDoesNotChangePaymentState() {
    UUID paymentId = UUID.fromString(
            "00000000-0000-0000-0000-000000000101"
    );
    UUID inquiryId = UUID.fromString(
            "00000000-0000-0000-0000-000000000201"
    );
    String reference = "PAY-FAILED-STATE-001";
    LocalDateTime createdAt = LocalDateTime.of(2026, 12, 16, 12, 0);

    Payment payment = new Payment(
            paymentId,
            reference,
            "idem-state-check",
            "hash-state-check",
            UUID.fromString("00000000-0000-0000-0000-000000000301"),
            UUID.fromString("00000000-0000-0000-0000-000000000401"),
            null,
            UUID.fromString("00000000-0000-0000-0000-000000000501"),
            inquiryId,
            new BillAmounts(
                    new BigDecimal("352.50"),
                    new BigDecimal("2.50"),
                    new BigDecimal("355.00")
            ),
            createdAt
    );

    payment.markFundsHeld(
            UUID.fromString("00000000-0000-0000-0000-000000000601"),
            createdAt
    );
    payment.markSentToBiller(createdAt.plusMinutes(1));
    payment.markFailed("biller refused", createdAt.plusMinutes(2));

    BillInquiry inquiry = mock(BillInquiry.class);
    when(inquiry.getBillerCode()).thenReturn("ELEC-01");

    PaymentRepository paymentRepository = mock(PaymentRepository.class);
    when(paymentRepository.findByReference(reference))
            .thenReturn(Optional.of(payment));

    BillInquiryRepository inquiryRepository =
            mock(BillInquiryRepository.class);
    when(inquiryRepository.findById(inquiryId))
            .thenReturn(Optional.of(inquiry));

    ReconciliationService service = new ReconciliationService(
            new PaymentReconciliationAdapter(
                    paymentRepository,
                    inquiryRepository
            )
    );

    List<ReconciliationItem> items = service.reconcile(List.of(
            new SettlementRecord(
                    reference,
                    "ELEC-01",
                    new BigDecimal("352.50")
            )
    ));

    assertEquals(1, items.size());
    assertEquals(
            ReconciliationDifferenceType.STATUS_MISMATCH,
            items.get(0).differenceType()
    );
    assertEquals(PaymentState.FAILED, payment.getState());

    verify(paymentRepository).findByReference(reference);
    verify(inquiryRepository).findById(inquiryId);
    verifyNoMoreInteractions(paymentRepository, inquiryRepository);
}

}