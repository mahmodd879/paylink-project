package com.paylink.paylink.payment;

import com.paylink.paylink.events.PaymentCompleted;
import com.paylink.paylink.events.PaymentFailed;
import com.paylink.paylink.payment.inquiry.BillInquiry;
import com.paylink.paylink.payment.inquiry.BillInquiryRepository;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillStatusQuery;
import com.paylink.paylink.payment.port.BillerPort;
import com.paylink.paylink.payment.port.WalletPort;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Resolves {@link PaymentState#UNKNOWN} payments by polling the biller after
 * 1, 5 and 15 minutes (FR-13, hard case #2).
 *
 * <p>The hold is never released while the outcome is unknown. A late success
 * captures it; a late refusal releases it and closes the payment as refunded.
 * If all attempts stay unknown, the payment is left open for reconciliation.</p>
 */
public class PaymentRetryServiceImpl implements PaymentRetryService {

    private static final String CHANGED_BY_SYSTEM = "SYSTEM";
    private static final String REFUSAL_REASON =
            "Biller refused the payment";

    private final PaymentRepository payments;
    private final BillInquiryRepository inquiries;
    private final BillerPort biller;
    private final WalletPort wallet;
    private final PaymentStatusHistoryRepository history;
    private final RetrySchedule schedule;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public PaymentRetryServiceImpl(
            PaymentRepository payments,
            BillInquiryRepository inquiries,
            BillerPort biller,
            WalletPort wallet,
            PaymentStatusHistoryRepository history,
            RetrySchedule schedule,
            Clock clock,
            ApplicationEventPublisher events
    ) {
        this.payments = Objects.requireNonNull(payments, "payments");
        this.inquiries = Objects.requireNonNull(inquiries, "inquiries");
        this.biller = Objects.requireNonNull(biller, "biller");
        this.wallet = Objects.requireNonNull(wallet, "wallet");
        this.history = Objects.requireNonNull(history, "history");
        this.schedule = Objects.requireNonNull(schedule, "schedule");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.events = Objects.requireNonNull(events, "events");
    }

    @Override
    @Transactional
    public PaymentView retry(UUID paymentId) {
        Payment payment = payments.findById(paymentId)
                .orElseThrow(() -> new PaymentNotRetryableException(
                        "Payment was not found"
                ));

        return retry(payment, LocalDateTime.now(clock));
    }

    @Override
    @Transactional
    public int processDueRetries() {
        LocalDateTime now = LocalDateTime.now(clock);
        int processed = 0;

        for (Payment payment : payments.findByState(PaymentState.UNKNOWN)) {
            if (isDue(payment, now)) {
                retry(payment, now);
                processed++;
            }
        }

        return processed;
    }

    private PaymentView retry(Payment payment, LocalDateTime now) {
        if (payment.getState() != PaymentState.UNKNOWN) {
            throw new PaymentNotRetryableException(
                    "Only UNKNOWN payments can be retried"
            );
        }

        if (payment.getRetryCount() >= schedule.maxAttempts()) {
            throw new PaymentNotRetryableException(
                    "No retry attempts left"
            );
        }

        BillInquiry inquiry = inquiries.findById(
                payment.getBillInquiryId()
        ).orElseThrow(() -> new PaymentNotRetryableException(
                "Bill inquiry was not found"
        ));

        BillPaymentStatus status = biller.queryStatus(new BillStatusQuery(
                billerCode(inquiry),
                payment.getReference()
        ));

        switch (status) {
            case SUCCESS -> complete(payment, inquiry, now);
            case REFUSED -> refund(payment, now);
            case UNKNOWN, ERROR -> keepUnknown(payment, now);
            default -> throw new IllegalStateException(
                    "Unsupported biller status: " + status
            );
        }

        payments.save(payment);
        return view(payment);
    }

    /**
     * The biller that answered the inquiry is the one to ask about the
     * payment. Rows created before the biller code was saved cannot be
     * routed, so they fail loudly instead of querying the wrong biller.
     */
    private String billerCode(BillInquiry inquiry) {
        String billerCode = inquiry.getBillerCode();

        if (billerCode == null || billerCode.isBlank()) {
            throw new PaymentNotRetryableException(
                    "Payment has no biller code"
            );
        }

        return billerCode;
    }

    private boolean isDue(Payment payment, LocalDateTime now) {
        if (payment.getState() != PaymentState.UNKNOWN) {
            return false;
        }

        if (payment.getRetryCount() >= schedule.maxAttempts()) {
            return false;
        }

        LocalDateTime unknownAt = payment.getUnknownAt();

        if (unknownAt == null) {
            return false;
        }

        LocalDateTime dueAt = unknownAt.plus(
                schedule.delayAt(payment.getRetryCount())
        );

        return !now.isBefore(dueAt);
    }

    private void complete(
            Payment payment,
            BillInquiry inquiry,
            LocalDateTime now
    ) {
        PaymentState before = payment.getState();
        payment.markCompleted(inquiry.getProviderReference(), now);
        wallet.capture(payment.getHoldId());
        record(payment, before, "Biller confirmed payment after retry", now);

        events.publishEvent(new PaymentCompleted(
                payment.getPaymentId(),
                payment.getCustomerId(),
                payment.getReference(),
                payment.getTotalAmount(),
                now
        ));
    }

    private void refund(Payment payment, LocalDateTime now) {
        PaymentState before = payment.getState();
        payment.markFailed(REFUSAL_REASON, now);
        record(payment, before, REFUSAL_REASON, now);

        wallet.release(payment.getHoldId());

        PaymentState failed = payment.getState();
        payment.markRefunded(now);
        record(payment, failed, "Hold released", now);

        events.publishEvent(new PaymentFailed(
                payment.getPaymentId(),
                payment.getCustomerId(),
                payment.getReference(),
                payment.getTotalAmount(),
                REFUSAL_REASON,
                now
        ));
    }

    private void keepUnknown(Payment payment, LocalDateTime now) {
        PaymentState before = payment.getState();
        payment.advanceRetry();

        String reason = payment.getRetryCount() >= schedule.maxAttempts()
                ? "No conclusive biller answer after "
                        + schedule.maxAttempts() + " retries"
                : "Biller still did not confirm the payment";

        payment.markUnknown(reason, now);
        record(payment, before, reason, now);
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
}
