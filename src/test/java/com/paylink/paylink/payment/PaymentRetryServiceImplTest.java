package com.paylink.paylink.payment;

import com.paylink.paylink.events.PaymentCompleted;
import com.paylink.paylink.events.PaymentFailed;
import com.paylink.paylink.events.RecordingEventPublisher;
import com.paylink.paylink.payment.inquiry.BillAmounts;
import com.paylink.paylink.payment.inquiry.BillInquiry;
import com.paylink.paylink.payment.inquiry.BillInquiryRepository;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.fake.FakeBillerPort;
import com.paylink.paylink.payment.port.fake.FakeWalletPort;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentRetryServiceImplTest {

    private static final UUID PAYMENT_ID = UUID.randomUUID();
    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID WALLET_ID = UUID.randomUUID();
    private static final UUID AGENT_ID = UUID.randomUUID();
    private static final UUID SERVICE_ID = UUID.randomUUID();
    private static final UUID INQUIRY_ID = UUID.randomUUID();
    private static final String BILLER_CODE = "ELECTRO";
    private static final String PROVIDER_REFERENCE = "PROV-1";
    private static final BigDecimal BILL = new BigDecimal("200.00");
    private static final BigDecimal FEE = new BigDecimal("5.00");
    private static final BigDecimal TOTAL = new BigDecimal("205.00");
    private static final LocalDateTime CREATED_AT =
            LocalDateTime.of(2026, 12, 10, 10, 0);

    private final FakeBillerPort biller = new FakeBillerPort();
    private final FakeWalletPort wallet =
            new FakeWalletPort(WALLET_ID, new BigDecimal("1000.00"));
    private final PaymentRepository payments =
            mock(PaymentRepository.class);
    private final BillInquiryRepository inquiries =
            mock(BillInquiryRepository.class);
    private final PaymentStatusHistoryRepository history =
            mock(PaymentStatusHistoryRepository.class);
    private final RetrySchedule schedule = RetrySchedule.defaultSchedule();
    private final RecordingEventPublisher events =
            new RecordingEventPublisher();
    private final Clock clock = Clock.fixed(
            Instant.parse("2026-12-10T10:00:00Z"),
            ZoneOffset.UTC
    );

    private UUID holdId;
    private PaymentRetryServiceImpl service;

    @BeforeEach
    void setUp() {

        holdId = wallet.hold(WALLET_ID, TOTAL, PAYMENT_ID);

        when(history.save(any(PaymentStatusHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(inquiries.findById(INQUIRY_ID))
                .thenReturn(Optional.of(inquiry()));

        service = new PaymentRetryServiceImpl(
                payments,
                inquiries,
                biller,
                wallet,
                history,
                schedule,
                clock,
                events
        );
    }

    private BillAmounts amounts() {
        return new BillAmounts(BILL, FEE, TOTAL);
    }

    private BillInquiry inquiry() {
        return new BillInquiry(
                INQUIRY_ID,
                CUSTOMER_ID,
                SERVICE_ID,
                BILLER_CODE,
                Map.of("meter", "123"),
                amounts(),
                PROVIDER_REFERENCE,
                CREATED_AT.minusMinutes(30),
                CREATED_AT.minusMinutes(25)
        );
    }

    private Payment unknownPayment(
            UUID paymentId,
            LocalDateTime unknownAt
    ) {
        Payment payment = new Payment(
                paymentId,
                "PAY-" + paymentId,
                "idem-" + paymentId,
                "hash-" + paymentId,
                CUSTOMER_ID,
                WALLET_ID,
                AGENT_ID,
                SERVICE_ID,
                INQUIRY_ID,
                amounts(),
                unknownAt.minusMinutes(10)
        );

        payment.markFundsHeld(holdId, unknownAt.minusMinutes(9));
        payment.markSentToBiller(unknownAt.minusMinutes(8));
        payment.markUnknown("timeout", unknownAt);
        return payment;
    }

    @Test
    void retry_success_completesAndCapturesTheHold() {

        Payment payment = unknownPayment(PAYMENT_ID, CREATED_AT.minusMinutes(2));
        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.of(payment));
        biller.respondToStatusWith(BillPaymentStatus.SUCCESS);

        PaymentView view = service.retry(PAYMENT_ID);

        assertEquals(PaymentState.COMPLETED, view.state());
        assertEquals(BILLER_CODE,
                biller.statusQueries().get(0).billerCode());
        assertEquals(payment.getReference(),
                biller.statusQueries().get(0).paymentReference());
        assertEquals(1, wallet.capturedHolds().size());
        assertEquals(0, BigDecimal.ZERO.compareTo(
                wallet.getBalances(WALLET_ID).heldBalance()));

        ArgumentCaptor<PaymentStatusHistory> captor =
                ArgumentCaptor.forClass(PaymentStatusHistory.class);
        verify(history).save(captor.capture());
        assertEquals(PaymentState.UNKNOWN, captor.getValue().getFromStatus());
        assertEquals(PaymentState.COMPLETED, captor.getValue().getToStatus());
    }

    @Test
    void retry_refused_releasesTheHoldAndRefunds() {

        Payment payment = unknownPayment(PAYMENT_ID, CREATED_AT.minusMinutes(2));
        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.of(payment));
        biller.respondToStatusWith(BillPaymentStatus.REFUSED);

        PaymentView view = service.retry(PAYMENT_ID);

        assertEquals(PaymentState.REFUNDED, view.state());
        assertEquals(1, wallet.releasedHolds().size());
        assertEquals(0, wallet.capturedHolds().size());
        assertEquals(0, new BigDecimal("1000.00").compareTo(
                wallet.getBalances(WALLET_ID).availableBalance()));
        assertEquals(0, BigDecimal.ZERO.compareTo(
                wallet.getBalances(WALLET_ID).heldBalance()));

        ArgumentCaptor<PaymentStatusHistory> captor =
                ArgumentCaptor.forClass(PaymentStatusHistory.class);
        verify(history, org.mockito.Mockito.atLeastOnce())
                .save(captor.capture());
        assertEquals(
                List.of(PaymentState.FAILED, PaymentState.REFUNDED),
                captor.getAllValues().stream()
                        .map(PaymentStatusHistory::getToStatus)
                        .toList()
        );
    }

    @Test
    void retry_stillUnknown_advancesTheCounterAndKeepsTheHold() {

        Payment payment = unknownPayment(PAYMENT_ID, CREATED_AT.minusMinutes(2));
        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.of(payment));
        biller.respondToStatusWith(BillPaymentStatus.UNKNOWN);

        PaymentView view = service.retry(PAYMENT_ID);

        assertEquals(PaymentState.UNKNOWN, view.state());
        assertEquals(1, payment.getRetryCount());
        assertEquals(CREATED_AT.minusMinutes(2), payment.getUnknownAt());
        assertEquals(0, TOTAL.compareTo(
                wallet.getBalances(WALLET_ID).heldBalance()));
        assertEquals(0, wallet.releasedHolds().size());
        assertEquals(0, wallet.capturedHolds().size());
    }

    @Test
    void retry_afterTheLastAttempt_stopsRetrying() {

        Payment payment = unknownPayment(PAYMENT_ID, CREATED_AT.minusMinutes(20));
        payment.advanceRetry();
        payment.advanceRetry();
        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.of(payment));
        biller.respondToStatusWith(BillPaymentStatus.UNKNOWN);

        PaymentView view = service.retry(PAYMENT_ID);

        assertEquals(PaymentState.UNKNOWN, view.state());
        assertEquals(3, payment.getRetryCount());
        assertThrows(
                PaymentNotRetryableException.class,
                () -> service.retry(PAYMENT_ID)
        );
    }

    @Test
    void retry_nonUnknownPayment_isRejected() {

        Payment payment = new Payment(
                PAYMENT_ID,
                "PAY-1",
                "idem-1",
                "hash-1",
                CUSTOMER_ID,
                WALLET_ID,
                AGENT_ID,
                SERVICE_ID,
                INQUIRY_ID,
                amounts(),
                CREATED_AT
        );
        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.of(payment));

        assertThrows(
                PaymentNotRetryableException.class,
                () -> service.retry(PAYMENT_ID)
        );
        assertEquals(0, biller.statusQueries().size());
    }

    @Test
    void retry_missingPayment_isRejected() {

        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.empty());

        assertThrows(
                PaymentNotRetryableException.class,
                () -> service.retry(PAYMENT_ID)
        );
    }

    @Test
    void retry_missingInquiry_isRejected() {

        Payment payment = unknownPayment(PAYMENT_ID, CREATED_AT.minusMinutes(2));
        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.of(payment));
        when(inquiries.findById(INQUIRY_ID)).thenReturn(Optional.empty());

        assertThrows(
                PaymentNotRetryableException.class,
                () -> service.retry(PAYMENT_ID)
        );
        assertEquals(0, biller.statusQueries().size());
    }

    @Test
    void retry_inquiryWithoutBillerCode_isRejected() {

        Payment payment = unknownPayment(PAYMENT_ID, CREATED_AT.minusMinutes(2));
        BillInquiry legacy = mock(BillInquiry.class);
        when(legacy.getBillerCode()).thenReturn(null);
        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.of(payment));
        when(inquiries.findById(INQUIRY_ID)).thenReturn(Optional.of(legacy));

        assertThrows(
                PaymentNotRetryableException.class,
                () -> service.retry(PAYMENT_ID)
        );
        assertEquals(0, biller.statusQueries().size());
    }

    @Test
    void processDueRetries_onlyProcessesPaymentsThatAreDue() {

        Payment due = unknownPayment(
                UUID.randomUUID(),
                CREATED_AT.minusMinutes(2)
        );
        Payment notDue = unknownPayment(
                UUID.randomUUID(),
                CREATED_AT.minusSeconds(30)
        );
        when(payments.findByState(PaymentState.UNKNOWN))
                .thenReturn(List.of(due, notDue));
        biller.respondToStatusWith(BillPaymentStatus.SUCCESS);

        int processed = service.processDueRetries();

        assertEquals(1, processed);
        assertEquals(1, biller.statusQueries().size());
    }

    @Test
    void processDueRetries_skipsPaymentsWithNoAttemptsLeft() {

        Payment exhausted = unknownPayment(
                UUID.randomUUID(),
                CREATED_AT.minusMinutes(20)
        );
        exhausted.advanceRetry();
        exhausted.advanceRetry();
        exhausted.advanceRetry();

        when(payments.findByState(PaymentState.UNKNOWN))
                .thenReturn(List.of(exhausted));

        assertEquals(0, service.processDueRetries());
        assertEquals(0, biller.statusQueries().size());
    }

    @Test
    void retry_lateSuccess_publishesPaymentCompletedOnce() {

        Payment payment = unknownPayment(PAYMENT_ID, CREATED_AT.minusMinutes(2));
        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.of(payment));
        biller.respondToStatusWith(BillPaymentStatus.SUCCESS);

        PaymentView view = service.retry(PAYMENT_ID);

        List<PaymentCompleted> published =
                events.eventsOfType(PaymentCompleted.class);

        assertEquals(1, published.size());
        assertEquals(view.paymentId(), published.get(0).paymentId());
        assertEquals(CUSTOMER_ID, published.get(0).customerId());
        assertEquals(0, TOTAL.compareTo(published.get(0).amount()));
        assertEquals(0, events.eventsOfType(PaymentFailed.class).size());
    }

    @Test
    void retry_lateRefusal_publishesPaymentFailedOnce() {

        Payment payment = unknownPayment(PAYMENT_ID, CREATED_AT.minusMinutes(2));
        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.of(payment));
        biller.respondToStatusWith(BillPaymentStatus.REFUSED);

        PaymentView view = service.retry(PAYMENT_ID);

        List<PaymentFailed> published =
                events.eventsOfType(PaymentFailed.class);

        assertEquals(1, published.size());
        assertEquals(view.paymentId(), published.get(0).paymentId());
        assertEquals(payment.getReference(), published.get(0).reference());
        assertEquals("Biller refused the payment", published.get(0).reason());
        assertEquals(0, events.eventsOfType(PaymentCompleted.class).size());
    }

    @Test
    void retry_stillUnknown_publishesNoEvent() {

        Payment payment = unknownPayment(PAYMENT_ID, CREATED_AT.minusMinutes(2));
        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.of(payment));
        biller.respondToStatusWith(BillPaymentStatus.UNKNOWN);

        service.retry(PAYMENT_ID);

        assertEquals(0, events.events().size());
    }
}
