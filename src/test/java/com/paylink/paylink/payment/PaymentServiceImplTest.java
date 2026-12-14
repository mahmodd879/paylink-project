package com.paylink.paylink.payment;

import com.paylink.paylink.events.PaymentCompleted;
import com.paylink.paylink.events.PaymentFailed;
import com.paylink.paylink.events.PaymentUnknown;
import com.paylink.paylink.events.RecordingEventPublisher;
import com.paylink.paylink.payment.inquiry.BillAmounts;
import com.paylink.paylink.payment.inquiry.BillInquiry;
import com.paylink.paylink.payment.inquiry.BillInquiryRepository;
import com.paylink.paylink.payment.inquiry.BillInquiryStatus;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerTimeoutException;
import com.paylink.paylink.payment.port.fake.FakeBillerCatalogPort;
import com.paylink.paylink.payment.port.fake.FakeBillerPort;
import com.paylink.paylink.payment.port.fake.FakeFeePort;
import com.paylink.paylink.payment.port.fake.FakeFraudPort;
import com.paylink.paylink.payment.port.fake.FakeWalletPort;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentServiceImplTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID WALLET_ID = UUID.randomUUID();
    private static final UUID AGENT_ID = UUID.randomUUID();
    private static final UUID SERVICE_ID = UUID.randomUUID();
    private static final UUID INQUIRY_ID = UUID.randomUUID();
    private static final String IDEMPOTENCY_KEY = "idem-1";
    private static final String PROVIDER_REFERENCE = "PROV-1";
    private static final BillerKey BILLER_KEY =
            new BillerKey("ELECTRO", "ELECTRICITY");
    private static final BigDecimal BILL = new BigDecimal("200.00");
    private static final BigDecimal FEE = new BigDecimal("5.00");
    private static final BigDecimal TOTAL = new BigDecimal("205.00");
    private static final LocalDateTime CREATED_AT =
            LocalDateTime.of(2026, 12, 10, 10, 0);

    private final FakeBillerCatalogPort catalog =
            new FakeBillerCatalogPort().withServiceId(SERVICE_ID);
    private final FakeBillerPort biller = new FakeBillerPort();
    private final FakeFeePort fees = new FakeFeePort();
    private final FakeFraudPort fraud = new FakeFraudPort();
    private final FakeWalletPort wallet =
            new FakeWalletPort(WALLET_ID, new BigDecimal("1000.00"));
    private final BillInquiryRepository inquiries =
            mock(BillInquiryRepository.class);
    private final PaymentRepository payments =
            mock(PaymentRepository.class);
    private final PaymentStatusHistoryRepository history =
            mock(PaymentStatusHistoryRepository.class);
    private final BillerCallbackLogRepository callbackLogs =
            mock(BillerCallbackLogRepository.class);
    private final Clock clock = Clock.fixed(
            Instant.parse("2026-12-10T10:00:00Z"),
            ZoneOffset.UTC
    );
    private final RecordingEventPublisher events =
            new RecordingEventPublisher();
    private final Map<String, Payment> store = new HashMap<>();

    private PaymentServiceImpl service;

    @BeforeEach
    void setUp() {

        when(payments.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            store.put(storeKey(payment.getCustomerId(),
                    payment.getIdempotencyKey()), payment);
            return payment;
        });

        when(payments.findByCustomerIdAndIdempotencyKey(any(), any()))
                .thenAnswer(invocation -> Optional.ofNullable(
                        store.get(storeKey(
                                invocation.getArgument(0),
                                invocation.getArgument(1)
                        ))
                ));

        when(history.save(any(PaymentStatusHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(callbackLogs.save(any(BillerCallbackLog.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(inquiries.findByInquiryIdAndCustomerId(INQUIRY_ID, CUSTOMER_ID))
                .thenReturn(Optional.of(activeInquiry()));

        service = new PaymentServiceImpl(
                inquiries,
                catalog,
                fees,
                fraud,
                wallet,
                biller,
                payments,
                history,
                callbackLogs,
                new PaymentProperties(),
                clock,
                events
        );
    }

    private static String storeKey(Object customerId, Object key) {
        return customerId + "|" + key;
    }

    private BillAmounts amounts() {
        return new BillAmounts(BILL, FEE, TOTAL);
    }

    private BillInquiry activeInquiry() {
        return new BillInquiry(
                INQUIRY_ID,
                CUSTOMER_ID,
                SERVICE_ID,
                BILLER_KEY.billerCode(),
                Map.of("meter", "123"),
                amounts(),
                PROVIDER_REFERENCE,
                CREATED_AT,
                CREATED_AT.plusMinutes(5)
        );
    }

    private PaymentRequest request() {
        return new PaymentRequest(
                CUSTOMER_ID,
                WALLET_ID,
                AGENT_ID,
                INQUIRY_ID,
                BILLER_KEY,
                IDEMPOTENCY_KEY
        );
    }

    private PaymentRequest requestWithoutAgent() {
        return new PaymentRequest(
                CUSTOMER_ID,
                WALLET_ID,
                null,
                INQUIRY_ID,
                BILLER_KEY,
                "idem-self-service"
        );
    }

    private void billerSucceeds() {
        biller.respondToPaymentWith(new BillPaymentResult(
                PROVIDER_REFERENCE,
                BillPaymentStatus.SUCCESS,
                "ok"
        ));
    }

    private List<PaymentState> recordedStates() {
        ArgumentCaptor<PaymentStatusHistory> captor =
                ArgumentCaptor.forClass(PaymentStatusHistory.class);
        verify(history, atLeastOnce()).save(captor.capture());

        return captor.getAllValues().stream()
                .map(PaymentStatusHistory::getToStatus)
                .toList();
    }

    @Test
    void pay_success_capturesTheHoldAndCompletes() {

        billerSucceeds();

        PaymentView view = service.pay(request());

        assertEquals(PaymentState.COMPLETED, view.state());
        assertEquals(0, new BigDecimal("795.00").compareTo(
                wallet.getBalances(WALLET_ID).availableBalance()));
        assertEquals(0, BigDecimal.ZERO.compareTo(
                wallet.getBalances(WALLET_ID).heldBalance()));
        assertEquals(1, wallet.capturedHolds().size());

        assertEquals(1, biller.payments().size());
        BillPaymentCommand command = biller.payments().get(0);
        assertEquals(PROVIDER_REFERENCE, command.providerReference());
        assertEquals(view.reference(), command.paymentReference());
        assertEquals(0, BILL.compareTo(command.amount()));

        assertEquals(1, fraud.requests().size());
        assertEquals(0, TOTAL.compareTo(fraud.requests().get(0).amount()));

        assertEquals(
                List.of(
                        PaymentState.INITIATED,
                        PaymentState.FUNDS_HELD,
                        PaymentState.SENT_TO_BILLER,
                        PaymentState.COMPLETED
                ),
                recordedStates()
        );
    }

    @Test
    void pay_marksTheInquiryAsUsed() {

        billerSucceeds();
        BillInquiry inquiry = activeInquiry();
        when(inquiries.findByInquiryIdAndCustomerId(INQUIRY_ID, CUSTOMER_ID))
                .thenReturn(Optional.of(inquiry));

        service.pay(request());

        assertEquals(BillInquiryStatus.USED, inquiry.getStatus());
    }

    @Test
    void pay_replaysSameIdempotencyKeyWithoutDoubleCharging() {

        billerSucceeds();

        PaymentView first = service.pay(request());
        PaymentView second = service.pay(request());

        assertEquals(first.paymentId(), second.paymentId());
        assertEquals(PaymentState.COMPLETED, second.state());
        assertEquals(1, biller.payments().size());
        assertEquals(1, wallet.capturedHolds().size());
    }

    @Test
    void pay_replayWithinTheRetentionWindow_returnsTheOriginalPayment() {

        Payment stored = new Payment(
                UUID.randomUUID(),
                "PAY-OLD",
                IDEMPOTENCY_KEY,
                PaymentServiceImpl.requestHash(request()),
                CUSTOMER_ID,
                WALLET_ID,
                AGENT_ID,
                SERVICE_ID,
                INQUIRY_ID,
                amounts(),
                CREATED_AT.minusHours(23)
        );
        store.put(storeKey(CUSTOMER_ID, IDEMPOTENCY_KEY), stored);

        PaymentView view = service.pay(request());

        assertEquals(stored.getPaymentId(), view.paymentId());
        assertEquals(0, biller.payments().size());
        assertEquals(0, wallet.capturedHolds().size());
    }

    @Test
    void pay_replayAfterTheRetentionWindow_isRejectedAsExpired() {

        Payment stored = new Payment(
                UUID.randomUUID(),
                "PAY-OLD",
                IDEMPOTENCY_KEY,
                PaymentServiceImpl.requestHash(request()),
                CUSTOMER_ID,
                WALLET_ID,
                AGENT_ID,
                SERVICE_ID,
                INQUIRY_ID,
                amounts(),
                CREATED_AT.minusHours(25)
        );
        store.put(storeKey(CUSTOMER_ID, IDEMPOTENCY_KEY), stored);

        IdempotencyExpiredException exception = assertThrows(
                IdempotencyExpiredException.class,
                () -> service.pay(request())
        );

        assertEquals("Idempotency key has expired", exception.getMessage());
        assertEquals(0, biller.payments().size());
        assertEquals(0, wallet.capturedHolds().size());
    }

    @Test
    void pay_successWithAgent_creditsFortyPercentOfTheFee() {

        billerSucceeds();

        PaymentView view = service.pay(request());

        assertEquals(1, wallet.commissions().size());

        FakeWalletPort.CommissionCredit credit =
                wallet.commissions().get(0);

        assertEquals(AGENT_ID, credit.agentId());
        assertEquals(0, new BigDecimal("2.00").compareTo(credit.amount()));
        assertEquals(view.paymentId(), credit.paymentId());
    }

    @Test
    void pay_successWithoutAgent_creditsNoCommission() {

        billerSucceeds();

        service.pay(requestWithoutAgent());

        assertEquals(0, wallet.commissions().size());
    }

    @Test
    void pay_replay_creditsTheCommissionOnlyOnce() {

        billerSucceeds();

        service.pay(request());
        service.pay(request());

        assertEquals(1, wallet.commissions().size());
    }

    @Test
    void pay_refusedPayment_creditsNoCommission() {

        biller.respondToPaymentWith(new BillPaymentResult(
                PROVIDER_REFERENCE,
                BillPaymentStatus.REFUSED,
                "Biller refused"
        ));

        PaymentView view = service.pay(request());

        assertEquals(PaymentState.REFUNDED, view.state());
        assertEquals(0, wallet.commissions().size());
    }

    @Test
    void pay_sameKeyWithDifferentRequest_isRejected() {

        store.put(
                storeKey(CUSTOMER_ID, IDEMPOTENCY_KEY),
                new Payment(
                        UUID.randomUUID(),
                        "PAY-OLD",
                        IDEMPOTENCY_KEY,
                        "another-hash",
                        CUSTOMER_ID,
                        WALLET_ID,
                        AGENT_ID,
                        SERVICE_ID,
                        INQUIRY_ID,
                        amounts(),
                        CREATED_AT
                )
        );

        assertThrows(
                IdempotencyConflictException.class,
                () -> service.pay(request())
        );

        assertEquals(0, biller.payments().size());
        assertEquals(0, wallet.capturedHolds().size());
    }

    @Test
    void pay_fraudRejects_rejectsWithoutHolding() {

        fraud.reject("velocity");
        BillInquiry inquiry = activeInquiry();
        when(inquiries.findByInquiryIdAndCustomerId(INQUIRY_ID, CUSTOMER_ID))
                .thenReturn(Optional.of(inquiry));

        PaymentView view = service.pay(request());

        assertEquals(BillInquiryStatus.ACTIVE, inquiry.getStatus());
        assertEquals(PaymentState.REJECTED, view.state());
        assertEquals("velocity", view.failureReason());
        assertEquals(0, biller.payments().size());
        assertEquals(0, wallet.capturedHolds().size());
        assertEquals(0, wallet.releasedHolds().size());
        assertEquals(0, new BigDecimal("1000.00").compareTo(
                wallet.getBalances(WALLET_ID).availableBalance()));
        assertEquals(
                List.of(PaymentState.INITIATED, PaymentState.REJECTED),
                recordedStates()
        );
    }

    @Test
    void pay_insufficientFunds_rejectsWithoutCallingTheBiller() {

        BillInquiry inquiry = activeInquiry();
        when(inquiries.findByInquiryIdAndCustomerId(INQUIRY_ID, CUSTOMER_ID))
                .thenReturn(Optional.of(inquiry));

        FakeWalletPort poorWallet =
                new FakeWalletPort(WALLET_ID, new BigDecimal("10.00"));
        PaymentServiceImpl poorService = new PaymentServiceImpl(
                inquiries,
                catalog,
                fees,
                fraud,
                poorWallet,
                biller,
                payments,
                history,
                callbackLogs,
                new PaymentProperties(),
                clock,
                events
        );

        PaymentView view = poorService.pay(request());

        assertEquals(BillInquiryStatus.ACTIVE, inquiry.getStatus());
        assertEquals(PaymentState.REJECTED, view.state());
        assertEquals(0, biller.payments().size());
        assertEquals(0, poorWallet.capturedHolds().size());
        assertEquals(0, new BigDecimal("10.00").compareTo(
                poorWallet.getBalances(WALLET_ID).availableBalance()));
    }

    @Test
    void pay_billerRefuses_releasesTheHoldAndRefunds() {

        BillInquiry inquiry = activeInquiry();
        when(inquiries.findByInquiryIdAndCustomerId(INQUIRY_ID, CUSTOMER_ID))
                .thenReturn(Optional.of(inquiry));

        biller.respondToPaymentWith(new BillPaymentResult(
                PROVIDER_REFERENCE,
                BillPaymentStatus.REFUSED,
                "account closed"
        ));

        PaymentView view = service.pay(request());

        assertEquals(BillInquiryStatus.USED, inquiry.getStatus());
        assertEquals(PaymentState.REFUNDED, view.state());
        assertEquals("account closed", view.failureReason());
        assertEquals(1, wallet.releasedHolds().size());
        assertEquals(0, wallet.capturedHolds().size());
        assertEquals(0, new BigDecimal("1000.00").compareTo(
                wallet.getBalances(WALLET_ID).availableBalance()));
        assertEquals(0, BigDecimal.ZERO.compareTo(
                wallet.getBalances(WALLET_ID).heldBalance()));
        assertEquals(
                List.of(
                        PaymentState.INITIATED,
                        PaymentState.FUNDS_HELD,
                        PaymentState.SENT_TO_BILLER,
                        PaymentState.FAILED,
                        PaymentState.REFUNDED
                ),
                recordedStates()
        );
    }

    @Test
    void pay_billerTimesOut_keepsTheFundsHeld() {

        BillInquiry inquiry = activeInquiry();
        when(inquiries.findByInquiryIdAndCustomerId(INQUIRY_ID, CUSTOMER_ID))
                .thenReturn(Optional.of(inquiry));

        biller.failPaymentWith(new BillerTimeoutException("no answer"));

        PaymentView view = service.pay(request());

        assertEquals(BillInquiryStatus.USED, inquiry.getStatus());
        assertEquals(PaymentState.UNKNOWN, view.state());
        assertEquals(0, new BigDecimal("795.00").compareTo(
                wallet.getBalances(WALLET_ID).availableBalance()));
        assertEquals(0, TOTAL.compareTo(
                wallet.getBalances(WALLET_ID).heldBalance()));
        assertEquals(0, wallet.releasedHolds().size());
        assertEquals(0, wallet.capturedHolds().size());
    }

    @Test
    void pay_billerUnknownStatus_keepsTheFundsHeld() {

        biller.respondToPaymentWith(new BillPaymentResult(
                PROVIDER_REFERENCE,
                BillPaymentStatus.UNKNOWN,
                null
        ));

        PaymentView view = service.pay(request());

        assertEquals(PaymentState.UNKNOWN, view.state());
        assertEquals(0, TOTAL.compareTo(
                wallet.getBalances(WALLET_ID).heldBalance()));
        assertEquals(0, wallet.releasedHolds().size());
    }

    @Test
    void pay_expiredInquiry_isRejected() {

        BillInquiry expired = new BillInquiry(
                INQUIRY_ID,
                CUSTOMER_ID,
                SERVICE_ID,
                BILLER_KEY.billerCode(),
                Map.of("meter", "123"),
                amounts(),
                PROVIDER_REFERENCE,
                CREATED_AT.minusMinutes(10),
                CREATED_AT.minusMinutes(5)
        );
        when(inquiries.findByInquiryIdAndCustomerId(INQUIRY_ID, CUSTOMER_ID))
                .thenReturn(Optional.of(expired));

        assertThrows(
                InquiryNotPayableException.class,
                () -> service.pay(request())
        );

        assertEquals(BillInquiryStatus.EXPIRED, expired.getStatus());
        verify(payments, never()).save(any(Payment.class));
        assertEquals(0, biller.payments().size());
    }

    @Test
    void pay_usedInquiry_isRejected() {

        BillInquiry used = activeInquiry();
        used.markUsed();
        when(inquiries.findByInquiryIdAndCustomerId(INQUIRY_ID, CUSTOMER_ID))
                .thenReturn(Optional.of(used));

        assertThrows(
                InquiryNotPayableException.class,
                () -> service.pay(request())
        );

        verify(payments, never()).save(any(Payment.class));
        assertEquals(0, biller.payments().size());
    }

    @Test
    void pay_unknownInquiry_isRejected() {

        when(inquiries.findByInquiryIdAndCustomerId(INQUIRY_ID, CUSTOMER_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                InquiryNotPayableException.class,
                () -> service.pay(request())
        );

        verify(payments, never()).save(any(Payment.class));
        assertEquals(0, biller.payments().size());
    }

    @Test
    void pay_serviceMismatch_isRejectedBeforeHolding() {

        catalog.withServiceId(UUID.randomUUID());

        assertThrows(
                InquiryNotPayableException.class,
                () -> service.pay(request())
        );

        assertEquals(0, biller.payments().size());
        assertEquals(0, wallet.capturedHolds().size());
        assertEquals(0, new BigDecimal("1000.00").compareTo(
                wallet.getBalances(WALLET_ID).availableBalance()));
    }

    @Test
    void pay_success_publishesPaymentCompletedOnce() {

        billerSucceeds();

        PaymentView view = service.pay(request());

        List<PaymentCompleted> published =
                events.eventsOfType(PaymentCompleted.class);

        assertEquals(1, published.size());
        assertEquals(view.paymentId(), published.get(0).paymentId());
        assertEquals(CUSTOMER_ID, published.get(0).customerId());
        assertEquals(view.reference(), published.get(0).reference());
        assertEquals(0, TOTAL.compareTo(published.get(0).amount()));
        assertEquals(CREATED_AT, published.get(0).occurredAt());
        assertEquals(0, events.eventsOfType(PaymentFailed.class).size());
    }

    @Test
    void pay_billerRefuses_publishesPaymentFailedOnce() {

        biller.respondToPaymentWith(new BillPaymentResult(
                PROVIDER_REFERENCE,
                BillPaymentStatus.REFUSED,
                "Biller refused"
        ));

        PaymentView view = service.pay(request());

        List<PaymentFailed> published =
                events.eventsOfType(PaymentFailed.class);

        assertEquals(1, published.size());
        assertEquals(view.paymentId(), published.get(0).paymentId());
        assertEquals(CUSTOMER_ID, published.get(0).customerId());
        assertEquals(view.reference(), published.get(0).reference());
        assertEquals("Biller refused", published.get(0).reason());
        assertEquals(0, events.eventsOfType(PaymentCompleted.class).size());
    }

    @Test
    void pay_insufficientFunds_publishesNoEvent() {

        when(inquiries.findByInquiryIdAndCustomerId(INQUIRY_ID, CUSTOMER_ID))
                .thenReturn(Optional.of(activeInquiry()));

        FakeWalletPort poorWallet =
                new FakeWalletPort(WALLET_ID, new BigDecimal("10.00"));
        PaymentServiceImpl poorService = new PaymentServiceImpl(
                inquiries,
                catalog,
                fees,
                fraud,
                poorWallet,
                biller,
                payments,
                history,
                callbackLogs,
                new PaymentProperties(),
                clock,
                events
        );

        poorService.pay(request());

        assertEquals(0, events.events().size());
    }

    @Test
    void pay_billerTimesOut_publishesPaymentUnknown() {

        biller.failPaymentWith(new BillerTimeoutException("Timeout"));

        service.pay(request());

        List<PaymentUnknown> unknown =
                events.eventsOfType(PaymentUnknown.class);

        assertEquals(1, unknown.size());
        assertEquals("Timeout", unknown.get(0).reason());
        assertEquals(0, events.eventsOfType(PaymentCompleted.class).size());
        assertEquals(0, events.eventsOfType(PaymentFailed.class).size());
    }

    @Test
    void pay_replay_publishesNoSecondEvent() {

        billerSucceeds();

        service.pay(request());
        service.pay(request());

        assertEquals(1, events.eventsOfType(PaymentCompleted.class).size());
        assertEquals(1, events.events().size());
    }

    @Test
    void applyBillerResult_unknownPaymentSuccess_completesAndCapturesOnce() {

        Payment payment = unknownPayment();
        when(payments.findByReferenceForUpdate("PAY-1"))
                .thenReturn(Optional.of(payment));

        BillerCallbackOutcome outcome = service.applyBillerResult(
                "PAY-1",
                true,
                "BILLER-TX-1",
                null
        );

        assertEquals(BillerCallbackOutcome.APPLIED, outcome);
        assertEquals(PaymentState.COMPLETED, payment.getState());
        assertEquals("BILLER-TX-1", payment.getBillerReference());
        assertEquals(1, wallet.capturedHolds().size());
        assertEquals(1, wallet.commissions().size());
        assertEquals(1, events.eventsOfType(PaymentCompleted.class).size());
    }

    @Test
    void applyBillerResult_unknownPaymentFailure_refundsAndPublishesFailed() {

        Payment payment = unknownPayment();
        when(payments.findByReferenceForUpdate("PAY-1"))
                .thenReturn(Optional.of(payment));

        BillerCallbackOutcome outcome = service.applyBillerResult(
                "PAY-1",
                false,
                "BILLER-TX-1",
                "Card declined"
        );

        assertEquals(BillerCallbackOutcome.APPLIED, outcome);
        assertEquals(PaymentState.REFUNDED, payment.getState());
        assertEquals("Card declined", payment.getFailureReason());
        assertEquals(1, wallet.releasedHolds().size());
        assertEquals(0, wallet.capturedHolds().size());
        assertEquals(1, events.eventsOfType(PaymentFailed.class).size());
    }

    @Test
    void applyBillerResult_duplicateSuccessCallback_isIgnored() {

        Payment payment = unknownPayment();
        when(payments.findByReferenceForUpdate("PAY-1"))
                .thenReturn(Optional.of(payment));

        service.applyBillerResult("PAY-1", true, "BILLER-TX-1", null);
        BillerCallbackOutcome second = service.applyBillerResult(
                "PAY-1",
                true,
                "BILLER-TX-2",
                null
        );

        assertEquals(BillerCallbackOutcome.DUPLICATE_IGNORED, second);
        assertEquals("BILLER-TX-1", payment.getBillerReference());
        assertEquals(1, wallet.capturedHolds().size());
        assertEquals(1, events.eventsOfType(PaymentCompleted.class).size());
    }

    @Test
    void applyBillerResult_duplicateFailureCallback_isIgnored() {

        Payment payment = unknownPayment();
        when(payments.findByReferenceForUpdate("PAY-1"))
                .thenReturn(Optional.of(payment));

        service.applyBillerResult("PAY-1", false, null, "Card declined");
        BillerCallbackOutcome second = service.applyBillerResult(
                "PAY-1",
                false,
                null,
                "Card declined"
        );

        assertEquals(BillerCallbackOutcome.DUPLICATE_IGNORED, second);
        assertEquals(1, wallet.releasedHolds().size());
        assertEquals(1, events.eventsOfType(PaymentFailed.class).size());
    }

    @Test
    void applyBillerResult_failureForCompletedPayment_isRejected() {

        Payment payment = unknownPayment();
        when(payments.findByReferenceForUpdate("PAY-1"))
                .thenReturn(Optional.of(payment));

        service.applyBillerResult("PAY-1", true, "BILLER-TX-1", null);
        BillerCallbackOutcome outcome = service.applyBillerResult(
                "PAY-1",
                false,
                null,
                "Late failure"
        );

        assertEquals(BillerCallbackOutcome.REJECTED, outcome);
        assertEquals(PaymentState.COMPLETED, payment.getState());
        assertEquals(0, wallet.releasedHolds().size());
        assertEquals(1, events.events().size());
    }

    @Test
    void applyBillerResult_paymentThatIsNotUnknown_isRejected() {

        Payment payment = new Payment(
                UUID.randomUUID(),
                "PAY-1",
                "idem-callback",
                "hash",
                CUSTOMER_ID,
                WALLET_ID,
                AGENT_ID,
                SERVICE_ID,
                INQUIRY_ID,
                amounts(),
                CREATED_AT
        );
        when(payments.findByReferenceForUpdate("PAY-1"))
                .thenReturn(Optional.of(payment));

        BillerCallbackOutcome outcome = service.applyBillerResult(
                "PAY-1",
                true,
                "BILLER-TX-1",
                null
        );

        assertEquals(BillerCallbackOutcome.REJECTED, outcome);
        assertEquals(PaymentState.INITIATED, payment.getState());
        assertEquals(0, wallet.capturedHolds().size());
        assertEquals(0, events.events().size());
    }

    @Test
    void applyBillerResult_blankBillerReference_fallsBackToThePaymentReference() {

        Payment payment = unknownPayment();
        when(payments.findByReferenceForUpdate("PAY-1"))
                .thenReturn(Optional.of(payment));

        service.applyBillerResult("PAY-1", true, "  ", null);

        assertEquals("PAY-1", payment.getBillerReference());
    }

    @Test
    void applyBillerResult_failureWithoutReason_usesADefaultReason() {

        Payment payment = unknownPayment();
        when(payments.findByReferenceForUpdate("PAY-1"))
                .thenReturn(Optional.of(payment));

        service.applyBillerResult("PAY-1", false, null, null);

        assertEquals(
                "Biller reported a failed payment",
                payment.getFailureReason()
        );
    }

    @Test
    void applyBillerResult_unknownReference_isNotFound() {

        when(payments.findByReferenceForUpdate("PAY-MISSING"))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.applyBillerResult(
                        "PAY-MISSING",
                        true,
                        "BILLER-TX-1",
                        null
                )
        );

        assertTrue(exception.getMessage().contains("not found"));
        assertEquals(0, wallet.capturedHolds().size());
        assertEquals(0, events.events().size());
    }

    private BillerCallbackLog lastCallbackLog() {
        ArgumentCaptor<BillerCallbackLog> captor =
                ArgumentCaptor.forClass(BillerCallbackLog.class);
        verify(callbackLogs, atLeastOnce()).save(captor.capture());

        List<BillerCallbackLog> saved = captor.getAllValues();
        return saved.get(saved.size() - 1);
    }

    @Test
    void applyBillerResult_appliedCallback_isLogged() {

        Payment payment = unknownPayment();
        when(payments.findByReferenceForUpdate("PAY-1"))
                .thenReturn(Optional.of(payment));

        service.applyBillerResult("PAY-1", true, "BILLER-TX-1", null);

        BillerCallbackLog callbackLog = lastCallbackLog();
        assertEquals("PAY-1", callbackLog.getPaymentReference());
        assertTrue(callbackLog.isSuccess());
        assertEquals("BILLER-TX-1", callbackLog.getBillerReference());
        assertEquals(BillerCallbackOutcome.APPLIED, callbackLog.getOutcome());
        assertEquals(CREATED_AT, callbackLog.getReceivedAt());
    }

    @Test
    void applyBillerResult_duplicateCallback_isLoggedAsIgnored() {

        Payment payment = unknownPayment();
        when(payments.findByReferenceForUpdate("PAY-1"))
                .thenReturn(Optional.of(payment));

        service.applyBillerResult("PAY-1", true, "BILLER-TX-1", null);
        service.applyBillerResult("PAY-1", true, "BILLER-TX-2", null);

        BillerCallbackLog callbackLog = lastCallbackLog();
        assertEquals(
                BillerCallbackOutcome.DUPLICATE_IGNORED,
                callbackLog.getOutcome()
        );
        assertEquals("BILLER-TX-2", callbackLog.getBillerReference());
    }

    @Test
    void applyBillerResult_rejectedCallback_isLoggedAsRejected() {

        Payment payment = unknownPayment();
        when(payments.findByReferenceForUpdate("PAY-1"))
                .thenReturn(Optional.of(payment));

        service.applyBillerResult("PAY-1", true, "BILLER-TX-1", null);
        service.applyBillerResult("PAY-1", false, null, "Late failure");

        BillerCallbackLog callbackLog = lastCallbackLog();
        assertEquals(BillerCallbackOutcome.REJECTED, callbackLog.getOutcome());
        assertEquals("Late failure", callbackLog.getFailureReason());
        assertFalse(callbackLog.isSuccess());
    }

    private Payment unknownPayment() {
        Payment payment = new Payment(
                UUID.randomUUID(),
                "PAY-1",
                "idem-callback",
                "hash",
                CUSTOMER_ID,
                WALLET_ID,
                AGENT_ID,
                SERVICE_ID,
                INQUIRY_ID,
                amounts(),
                CREATED_AT.minusMinutes(5)
        );
        UUID holdId = wallet.hold(
                WALLET_ID,
                TOTAL,
                payment.getPaymentId()
        );
        payment.markFundsHeld(holdId, CREATED_AT.minusMinutes(4));
        payment.markSentToBiller(CREATED_AT.minusMinutes(3));
        payment.markUnknown("Biller did not confirm", CREATED_AT.minusMinutes(2));
        return payment;
    }
}
