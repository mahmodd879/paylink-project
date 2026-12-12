package com.paylink.paylink.payment;

import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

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
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException(
                    "Payment reference cannot be blank"
            );
        }

        Payment payment = payments.findByReference(reference)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Payment not found: " + reference
                ));

        List<PaymentHistoryEntry> trail = history
                .findByPaymentIdOrderByCreatedAtAsc(payment.getPaymentId())
                .stream()
                .map(PaymentHistoryEntry::from)
                .toList();

        return new PaymentDetailView(PaymentView.from(payment), trail);
    }
}
