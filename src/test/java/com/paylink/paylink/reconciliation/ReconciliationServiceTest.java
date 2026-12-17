package com.paylink.paylink.reconciliation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.paylink.paylink.payment.port.PaymentReconciliationPort;
import com.paylink.paylink.payment.port.PaymentReconciliationPort
        .PaymentReconciliationView;

import java.io.StringReader;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import java.time.LocalDate;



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
@Test
void reconcileAndSavePersistsFailedPaymentDiscrepancy() {
    UUID paymentId = UUID.fromString(
            "00000000-0000-0000-0000-000000000801"
    );

    PaymentReconciliationView payment =
            new PaymentReconciliationView(
                    paymentId,
                    "PAY-FAILED-801",
                    "ELEC-01",
                    new BigDecimal("352.50"),
                    "FAILED"
            );

    PaymentReconciliationPort paymentPort = reference ->
            Optional.of(payment);

    ReconciliationReportRepository reportRepository =
            mock(ReconciliationReportRepository.class);

    when(reportRepository.save(any(ReconciliationReport.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

    ReconciliationService service = new ReconciliationService(
            paymentPort,
            reportRepository
    );

    ReconciliationReport saved = service.reconcileAndSave(
            "ELEC-01",
            LocalDate.of(2026, 12, 16),
            List.of(new SettlementRecord(
                    "PAY-FAILED-801",
                    "ELEC-01",
                    new BigDecimal("352.50")
            ))
    );

    assertNotNull(saved.generatedAt());
    assertEquals("ELEC-01", saved.billerCode());
    assertEquals(1, saved.items().size());
    assertEquals(
            ReconciliationDifferenceType.STATUS_MISMATCH,
            saved.items().get(0).differenceType()
    );
    assertTrue(saved.items().get(0).requiresManualReview());

    verify(reportRepository).save(saved);
}
@Test
void malformedCsvDoesNotSavePartialReport() {
    PaymentReconciliationPort paymentPort =
            mock(PaymentReconciliationPort.class);
    ReconciliationReportRepository reportRepository =
            mock(ReconciliationReportRepository.class);

    ReconciliationService service = new ReconciliationService(
            paymentPort,
            reportRepository
    );

    String csv = "payment_reference,bill_amount\n"
            + "PAY-VALID-001,100.00\n"
            + "PAY-BAD-002,not-a-number\n";

    assertThrows(
            SettlementCsvParser.SettlementFileParsingException.class,
            () -> service.reconcileCsvAndSave(
                    "ELEC-01",
                    LocalDate.of(2026, 12, 16),
                    new StringReader(csv)
            )
    );

    verifyNoInteractions(paymentPort, reportRepository);
}
}