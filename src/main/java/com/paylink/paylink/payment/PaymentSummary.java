package com.paylink.paylink.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/** One row in a customer's payment list (FR-20). */
public record PaymentSummary(
        UUID paymentId,
        String reference,
        PaymentState state,
        BigDecimal billAmount,
        BigDecimal serviceFee,
        BigDecimal totalAmount,
        LocalDateTime createdAt
) {

    public PaymentSummary {
        Objects.requireNonNull(paymentId, "paymentId");
        Objects.requireNonNull(reference, "reference");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(billAmount, "billAmount");
        Objects.requireNonNull(serviceFee, "serviceFee");
        Objects.requireNonNull(totalAmount, "totalAmount");
        Objects.requireNonNull(createdAt, "createdAt");
    }

    /** Projects a payment entity onto one list row. */
    public static PaymentSummary from(Payment payment) {
        Objects.requireNonNull(payment, "payment");

        return new PaymentSummary(
                payment.getPaymentId(),
                payment.getReference(),
                payment.getState(),
                payment.getBillAmount(),
                payment.getServiceFee(),
                payment.getTotalAmount(),
                payment.getCreatedAt()
        );
    }
}
