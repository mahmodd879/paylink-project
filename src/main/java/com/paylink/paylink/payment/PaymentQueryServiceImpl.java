package com.paylink.paylink.payment;

import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Reads one payment and its full status trail by reference (FR-20).
 * Read-only: searching never changes a payment.
 */
public class PaymentQueryServiceImpl implements PaymentQueryService {

    private final PaymentRepository payments;
    private final PaymentStatusHistoryRepository history;

    public PaymentQueryServiceImpl(
            PaymentRepository payments,
            PaymentStatusHistoryRepository history
    ) {
        this.payments = Objects.requireNonNull(payments, "payments");
        this.history = Objects.requireNonNull(history, "history");
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentDetailView findByReference(String reference) {
        Payment payment = paymentByReference(reference);

        return PaymentDetailView.of(
                payment,
                history.findByPaymentIdOrderByCreatedAtAsc(
                        payment.getPaymentId()
                )
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentSummary> listByCustomer(UUID customerId) {
        Objects.requireNonNull(customerId, "customerId");

        return payments.findByCustomerIdOrderByCreatedAtDesc(customerId)
                .stream()
                .map(PaymentSummary::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentHistoryEntry> historyOf(String reference) {
        Payment payment = paymentByReference(reference);

        return history.findByPaymentIdOrderByCreatedAtAsc(
                        payment.getPaymentId()
                )
                .stream()
                .map(PaymentHistoryEntry::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentSummary> listUnresolved() {
        return payments.findByState(PaymentState.UNKNOWN)
                .stream()
                .map(PaymentSummary::from)
                .toList();
    }

    private Payment paymentByReference(String reference) {
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException(
                    "Payment reference cannot be blank"
            );
        }

        return payments.findByReference(reference)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Payment not found: " + reference
                ));
    }
}
