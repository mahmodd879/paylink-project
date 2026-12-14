package com.paylink.paylink.payment;

import com.paylink.paylink.events.PaymentCompleted;
import com.paylink.paylink.events.PaymentFailed;
import com.paylink.paylink.events.PaymentUnknown;
import com.paylink.paylink.payment.inquiry.BillAmounts;
import com.paylink.paylink.payment.inquiry.BillInquiry;
import com.paylink.paylink.payment.inquiry.BillInquiryRepository;
import com.paylink.paylink.payment.inquiry.BillInquiryStatus;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;
import com.paylink.paylink.payment.port.BillerCatalogPort;
import com.paylink.paylink.payment.port.BillerPort;
import com.paylink.paylink.payment.port.BillerServiceInfo;
import com.paylink.paylink.payment.port.BillerTimeoutException;
import com.paylink.paylink.payment.port.BillerUnavailableException;
import com.paylink.paylink.payment.port.FeeBreakdown;
import com.paylink.paylink.payment.port.FeePort;
import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;
import com.paylink.paylink.payment.port.FraudPort;
import com.paylink.paylink.payment.port.WalletPort;
import com.paylink.paylink.wallet.InsufficientFundsException;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Runs a payment through the state machine (FR-9, FR-11, FR-18).
 *
 * <p>The order matters for money safety:</p>
 * <ol>
 *     <li>Replay the idempotency key before any side effect (FR-10).</li>
 *     <li>Validate the inquiry and reserve the funds.</li>
 *     <li>Send the instruction to the biller.</li>
 *     <li>On success capture the hold; on refusal release it; on timeout keep
 *     it reserved and leave the payment {@link PaymentState#UNKNOWN}.</li>
 * </ol>
 */
public class PaymentServiceImpl implements PaymentService {

    private static final String CHANGED_BY_SYSTEM = "SYSTEM";
    private static final String DEFAULT_REFUSAL =
            "Biller refused the payment";
    private static final String DEFAULT_UNKNOWN =
            "Biller did not confirm the payment";
    private static final String DEFAULT_CALLBACK_FAILURE =
            "Biller reported a failed payment";
    private static final String HASH_ALGORITHM = "SHA-256";

    private final BillInquiryRepository inquiries;
    private final BillerCatalogPort catalog;
    private final FeePort fees;
    private final FraudPort fraud;
    private final WalletPort wallet;
    private final BillerPort biller;
    private final PaymentRepository payments;
    private final PaymentStatusHistoryRepository history;
    private final BillerCallbackLogRepository callbackLogs;
    private final Duration idempotencyRetention;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public PaymentServiceImpl(
            BillInquiryRepository inquiries,
            BillerCatalogPort catalog,
            FeePort fees,
            FraudPort fraud,
            WalletPort wallet,
            BillerPort biller,
            PaymentRepository payments,
            PaymentStatusHistoryRepository history,
            BillerCallbackLogRepository callbackLogs,
            PaymentProperties properties,
            Clock clock,
            ApplicationEventPublisher events
    ) {
        this.inquiries = Objects.requireNonNull(inquiries, "inquiries");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.fees = Objects.requireNonNull(fees, "fees");
        this.fraud = Objects.requireNonNull(fraud, "fraud");
        this.wallet = Objects.requireNonNull(wallet, "wallet");
        this.biller = Objects.requireNonNull(biller, "biller");
        this.payments = Objects.requireNonNull(payments, "payments");
        this.history = Objects.requireNonNull(history, "history");
        this.callbackLogs = Objects.requireNonNull(
                callbackLogs,
                "callbackLogs"
        );
        this.idempotencyRetention = Objects.requireNonNull(
                properties,
                "properties"
        ).getIdempotencyRetention();
        this.clock = Objects.requireNonNull(clock, "clock");
        this.events = Objects.requireNonNull(events, "events");
    }

    @Override
    @Transactional
    public PaymentView pay(PaymentRequest request) {
        Objects.requireNonNull(request, "request");

        String requestHash = requestHash(request);
        LocalDateTime now = LocalDateTime.now(clock);

        Optional<Payment> existing =
                payments.findByCustomerIdAndIdempotencyKey(
                        request.customerId(),
                        request.idempotencyKey()
                );

        if (existing.isPresent()) {
            return replay(existing.get(), requestHash, now);
        }

        BillInquiry inquiry = payableInquiry(request, now);

        BillAmounts amounts = new BillAmounts(
                inquiry.getBillAmount(),
                inquiry.getServiceFee(),
                inquiry.getTotalAmount()
        );

        Payment payment = createPayment(
                request,
                inquiry,
                amounts,
                requestHash,
                now
        );

        FraudDecision decision = fraud.check(new FraudCheckRequest(
                request.customerId(),
                request.agentId(),
                request.biller(),
                amounts.totalAmount()
        ));

        if (!decision.allowed()) {
            return reject(payment, decision.reason(), now);
        }

        UUID holdId;
        try {
            holdId = wallet.hold(
                    request.walletId(),
                    amounts.totalAmount(),
                    payment.getPaymentId()
            );
        } catch (InsufficientFundsException exception) {
            return reject(payment, "Insufficient funds", now);
        }

        inquiry.markUsed();
        inquiries.save(inquiry);

        holdFunds(payment, holdId, now);
        sendToBiller(payment, now);

        try {
            BillPaymentResult result = biller.pay(new BillPaymentCommand(
                    inquiry.getProviderReference(),
                    request.biller(),
                    amounts.billAmount(),
                    payment.getReference()
            ));
            return settle(payment, result, now);
        } catch (BillerTimeoutException | BillerUnavailableException exception) {
            return keepUnknown(payment, exception.getMessage(), now);
        }
    }

    @Override
    @Transactional
    public BillerCallbackOutcome applyBillerResult(
            String paymentReference,
            boolean success,
            String billerRef,
            String failureReason
    ) {
        if (paymentReference == null || paymentReference.isBlank()) {
            throw new IllegalArgumentException(
                    "Payment reference cannot be blank"
            );
        }

        Payment payment = payments.findByReferenceForUpdate(paymentReference)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Payment not found: " + paymentReference
                ));

        PaymentState state = payment.getState();
        LocalDateTime now = LocalDateTime.now(clock);
        BillerCallbackOutcome outcome;

        if (isDuplicateCallback(state, success)) {
            outcome = BillerCallbackOutcome.DUPLICATE_IGNORED;

        } else if (state != PaymentState.UNKNOWN) {
            outcome = BillerCallbackOutcome.REJECTED;

        } else if (success) {
            completeFromCallback(payment, billerRef, now);
            outcome = BillerCallbackOutcome.APPLIED;

        } else {
            refund(
                    payment,
                    callbackFailureReason(failureReason),
                    now
            );
            outcome = BillerCallbackOutcome.APPLIED;
        }

        callbackLogs.save(BillerCallbackLog.of(
                paymentReference,
                success,
                billerRef,
                failureReason,
                outcome,
                now
        ));

        return outcome;
    }

    private static boolean isDuplicateCallback(
            PaymentState state,
            boolean success
    ) {
        return success
                ? state == PaymentState.COMPLETED
                : state == PaymentState.REFUNDED;
    }

    private static String callbackFailureReason(String failureReason) {
        return failureReason == null || failureReason.isBlank()
                ? DEFAULT_CALLBACK_FAILURE
                : failureReason;
    }

    /**
     * A late success captures the hold that was kept while the payment was
     * UNKNOWN. The provider reference falls back to our own reference when the
     * callback does not carry one.
     */
    private void completeFromCallback(
            Payment payment,
            String billerRef,
            LocalDateTime now
    ) {
        String reference = billerRef == null || billerRef.isBlank()
                ? payment.getReference()
                : billerRef;

        PaymentState before = payment.getState();
        payment.markCompleted(reference, now);
        wallet.capture(payment.getHoldId());
        creditAgentCommission(payment);
        record(payment, before, "Biller callback confirmed payment", now);

        payments.save(payment);
        publishCompleted(payment, now);
    }

    private PaymentView replay(
            Payment payment,
            String requestHash,
            LocalDateTime now
    ) {
        LocalDateTime expiresAt =
                payment.idempotencyExpiresAt(idempotencyRetention);

        if (!now.isBefore(expiresAt)) {
            throw new IdempotencyExpiredException(
                    "Idempotency key has expired"
            );
        }

        if (!payment.getRequestHash().equals(requestHash)) {
            throw new IdempotencyConflictException(
                    "Idempotency key was already used for another request"
            );
        }

        return view(payment);
    }

    private BillInquiry payableInquiry(
            PaymentRequest request,
            LocalDateTime now
    ) {
        BillInquiry inquiry = inquiries.findByInquiryIdAndCustomerId(
                request.inquiryId(),
                request.customerId()
        ).orElseThrow(() -> new InquiryNotPayableException(
                "Bill inquiry was not found"
        ));

        if (inquiry.getStatus() != BillInquiryStatus.ACTIVE) {
            throw new InquiryNotPayableException(
                    "Bill inquiry is no longer active"
            );
        }

        if (inquiry.isExpiredAt(now)) {
            inquiry.markExpired();
            inquiries.save(inquiry);
            throw new InquiryNotPayableException(
                    "Bill inquiry has expired"
            );
        }

        BillerServiceInfo service = catalog.resolveService(
                request.biller(),
                inquiry.getInputValues()
        );

        if (!service.serviceId().equals(inquiry.getServiceId())) {
            throw new InquiryNotPayableException(
                    "Bill inquiry does not belong to this biller service"
            );
        }

        return inquiry;
    }

    private Payment createPayment(
            PaymentRequest request,
            BillInquiry inquiry,
            BillAmounts amounts,
            String requestHash,
            LocalDateTime now
    ) {
        Payment payment = new Payment(
                UUID.randomUUID(),
                newReference(),
                request.idempotencyKey(),
                requestHash,
                request.customerId(),
                request.walletId(),
                request.agentId(),
                inquiry.getServiceId(),
                inquiry.getInquiryId(),
                amounts,
                now
        );

        payments.save(payment);
        record(payment, null, "Payment initiated", now);
        return payment;
    }

    private void holdFunds(
            Payment payment,
            UUID holdId,
            LocalDateTime now
    ) {
        PaymentState before = payment.getState();
        payment.markFundsHeld(holdId, now);
        record(payment, before, "Funds held", now);
        payments.save(payment);
    }

    private void sendToBiller(Payment payment, LocalDateTime now) {
        PaymentState before = payment.getState();
        payment.markSentToBiller(now);
        record(payment, before, "Sent to biller", now);
        payments.save(payment);
    }

    private PaymentView settle(
            Payment payment,
            BillPaymentResult result,
            LocalDateTime now
    ) {
        switch (result.status()) {
            case SUCCESS -> {
                PaymentState before = payment.getState();
                payment.markCompleted(result.providerReference(), now);
                wallet.capture(payment.getHoldId());
                creditAgentCommission(payment);
                record(payment, before, "Biller confirmed payment", now);
                publishCompleted(payment, now);
            }
            case REFUSED -> {
                return refund(payment, result.message(), now);
            }
            case UNKNOWN, ERROR -> {
                return keepUnknown(payment, result.message(), now);
            }
            default -> throw new IllegalStateException(
                    "Unsupported biller status: " + result.status()
            );
        }

        payments.save(payment);
        return view(payment);
    }

    /**
     * Pays the agent commission of a completed agent-assisted payment
     * (FR-17). A self-service payment or a zero fee pays nothing.
     */
    private void creditAgentCommission(Payment payment) {
        UUID agentId = payment.getAgentId();

        if (agentId == null) {
            return;
        }

        BigDecimal commission = fees.commission(new FeeBreakdown(
                payment.getServiceFee(),
                payment.getTotalAmount()
        ));

        if (commission.signum() == 0) {
            return;
        }

        wallet.creditCommission(
                agentId,
                commission,
                payment.getPaymentId()
        );
    }

    /**
     * Announces a confirmed payment to the rest of the system. Listeners must
     * use {@code @TransactionalEventListener(phase = AFTER_COMMIT)} so a
     * notification is never sent for a payment that was rolled back.
     */
    private void publishCompleted(Payment payment, LocalDateTime now) {
        events.publishEvent(new PaymentCompleted(
                payment.getPaymentId(),
                payment.getCustomerId(),
                payment.getReference(),
                payment.getTotalAmount(),
                now
        ));
    }

    /** Announces a confirmed failure whose hold has already been released. */
    private void publishFailed(
            Payment payment,
            String reason,
            LocalDateTime now
    ) {
        events.publishEvent(new PaymentFailed(
                payment.getPaymentId(),
                payment.getCustomerId(),
                payment.getReference(),
                payment.getTotalAmount(),
                reason,
                now
        ));
    }

    private PaymentView refund(
            Payment payment,
            String message,
            LocalDateTime now
    ) {
        String reason = message == null ? DEFAULT_REFUSAL : message;

        PaymentState before = payment.getState();
        payment.markFailed(reason, now);
        record(payment, before, reason, now);

        wallet.release(payment.getHoldId());

        PaymentState failed = payment.getState();
        payment.markRefunded(now);
        record(payment, failed, "Hold released", now);

        payments.save(payment);
        publishFailed(payment, reason, now);
        return view(payment);
    }

    private PaymentView keepUnknown(
            Payment payment,
            String message,
            LocalDateTime now
    ) {
        String reason = message == null ? DEFAULT_UNKNOWN : message;

        PaymentState before = payment.getState();
        payment.markUnknown(reason, now);
        record(payment, before, reason, now);

        payments.save(payment);

        // Only the first move into UNKNOWN is news for the customer; the
        // retry job keeps the payment UNKNOWN without re-notifying.
        if (before != PaymentState.UNKNOWN) {
            events.publishEvent(new PaymentUnknown(
                    payment.getPaymentId(),
                    payment.getCustomerId(),
                    payment.getReference(),
                    payment.getTotalAmount(),
                    reason,
                    now
            ));
        }

        return view(payment);
    }

    private PaymentView reject(
            Payment payment,
            String message,
            LocalDateTime now
    ) {
        String reason = message == null ? "Payment rejected" : message;

        PaymentState before = payment.getState();
        payment.reject(reason, now);
        record(payment, before, reason, now);

        payments.save(payment);
        return view(payment);
    }

    private void record(
            Payment payment,
            PaymentState from,
            String reason,
            LocalDateTime now
    ) {
        history.save(PaymentStatusHistory.of(
                payment,
                from,
                reason,
                CHANGED_BY_SYSTEM,
                now
        ));
    }

    private PaymentView view(Payment payment) {
        return PaymentView.from(payment);
    }

    private static String newReference() {
        return "PAY-" + UUID.randomUUID();
    }

    static String requestHash(PaymentRequest request) {
        String raw = String.join(
                "|",
                request.customerId().toString(),
                request.walletId().toString(),
                request.agentId() == null
                        ? "-"
                        : request.agentId().toString(),
                request.inquiryId().toString(),
                request.biller().billerCode(),
                request.biller().serviceCode()
        );

        try {
            MessageDigest digest =
                    MessageDigest.getInstance(HASH_ALGORITHM);
            byte[] hash = digest.digest(
                    raw.getBytes(StandardCharsets.UTF_8)
            );
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 is not available",
                    exception
            );
        }
    }
}
