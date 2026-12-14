package com.paylink.paylink.payment;

import com.paylink.paylink.payment.inquiry.BillAmounts;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** The support search reads one payment and its full trail (FR-20). */
class PaymentQueryServiceImplTest {

    private static final UUID PAYMENT_ID = UUID.randomUUID();
    private static final String REFERENCE = "PAY-1";
    private static final LocalDateTime CREATED_AT =
            LocalDateTime.of(2026, 12, 12, 10, 0);

    private final PaymentRepository payments =
            mock(PaymentRepository.class);
    private final PaymentStatusHistoryRepository history =
            mock(PaymentStatusHistoryRepository.class);

    private PaymentQueryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PaymentQueryServiceImpl(payments, history);
    }

    private Payment payment() {
        return new Payment(
                PAYMENT_ID,
                REFERENCE,
                "idem-1",
                "hash-1",
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BillAmounts(
                        new BigDecimal("350.00"),
                        new BigDecimal("2.50"),
                        new BigDecimal("352.50")
                ),
                CREATED_AT
        );
    }

    @Test
    void findByReference_shouldReturnThePaymentAndItsHistory() {

        Payment payment = payment();
        List<PaymentStatusHistory> trail = List.of(
                new PaymentStatusHistory(
                        UUID.randomUUID(),
                        PAYMENT_ID,
                        null,
                        PaymentState.INITIATED,
                        "Payment initiated",
                        "SYSTEM",
                        CREATED_AT
                ),
                new PaymentStatusHistory(
                        UUID.randomUUID(),
                        PAYMENT_ID,
                        PaymentState.INITIATED,
                        PaymentState.REJECTED,
                        "Insufficient funds",
                        "SYSTEM",
                        CREATED_AT.plusSeconds(1)
                )
        );

        when(payments.findByReference(REFERENCE))
                .thenReturn(Optional.of(payment));
        when(history.findByPaymentIdOrderByCreatedAtAsc(PAYMENT_ID))
                .thenReturn(trail);

        PaymentDetailView detail = service.findByReference(REFERENCE);

        assertEquals(REFERENCE, detail.payment().reference());
        assertEquals(PaymentState.INITIATED,
                detail.payment().state());
        assertEquals(2, detail.history().size());
        assertEquals(PaymentState.REJECTED,
                detail.history().get(1).toStatus());
        assertEquals("Insufficient funds",
                detail.history().get(1).reason());

        verify(payments).findByReference(REFERENCE);
        verify(history).findByPaymentIdOrderByCreatedAtAsc(PAYMENT_ID);
    }

    @Test
    void findByReference_unknownReference_shouldSayNotFound() {

        when(payments.findByReference("PAY-404"))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.findByReference("PAY-404")
        );

        assertTrue(exception.getMessage().contains("not found"));
    }

    @Test
    void findByReference_blankReference_shouldBeRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.findByReference("  ")
        );

        verifyNoInteractions(payments, history);
    }

    @Test
    void listByCustomer_shouldReturnThePaymentsOfThatCustomer() {

        Payment payment = payment();

        when(payments.findByCustomerIdOrderByCreatedAtDesc(
                payment.getCustomerId()))
                .thenReturn(List.of(payment));

        List<PaymentSummary> summaries =
                service.listByCustomer(payment.getCustomerId());

        assertEquals(1, summaries.size());
        assertEquals(REFERENCE, summaries.get(0).reference());
        assertEquals(PaymentState.INITIATED, summaries.get(0).state());
        assertEquals(0, new BigDecimal("352.50")
                .compareTo(summaries.get(0).totalAmount()));
    }

    @Test
    void listByCustomer_withoutPayments_shouldReturnAnEmptyList() {

        UUID customerId = UUID.randomUUID();

        when(payments.findByCustomerIdOrderByCreatedAtDesc(customerId))
                .thenReturn(List.of());

        assertTrue(service.listByCustomer(customerId).isEmpty());
    }

    @Test
    void listByCustomer_missingCustomer_shouldBeRejected() {

        assertThrows(
                NullPointerException.class,
                () -> service.listByCustomer(null)
        );

        verifyNoInteractions(payments);
    }

    @Test
    void historyOf_shouldReturnTheTimelineOfThatPayment() {

        Payment payment = payment();
        List<PaymentStatusHistory> trail = List.of(
                PaymentStatusHistory.of(
                        payment,
                        PaymentState.INITIATED,
                        "Payment created",
                        "SYSTEM",
                        CREATED_AT
                )
        );

        when(payments.findByReference(REFERENCE))
                .thenReturn(Optional.of(payment));
        when(history.findByPaymentIdOrderByCreatedAtAsc(PAYMENT_ID))
                .thenReturn(trail);

        List<PaymentHistoryEntry> timeline = service.historyOf(REFERENCE);

        assertEquals(1, timeline.size());
        assertEquals(PaymentState.INITIATED, timeline.get(0).toStatus());
        assertEquals("SYSTEM", timeline.get(0).changedBy());
    }

    @Test
    void historyOf_unknownReference_shouldSayNotFound() {

        when(payments.findByReference("PAY-404"))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.historyOf("PAY-404")
        );

        assertTrue(exception.getMessage().contains("not found"));
        verifyNoInteractions(history);
    }

    @Test
    void listUnresolved_shouldReturnTheUnknownPayments() {

        Payment payment = payment();

        when(payments.findByState(PaymentState.UNKNOWN))
                .thenReturn(List.of(payment));

        List<PaymentSummary> summaries = service.listUnresolved();

        assertEquals(1, summaries.size());
        assertEquals(REFERENCE, summaries.get(0).reference());
        assertEquals(PaymentState.INITIATED, summaries.get(0).state());
    }
}
