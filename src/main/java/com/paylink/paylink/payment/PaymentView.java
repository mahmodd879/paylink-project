package com.paylink.paylink.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/** The payment state returned to the caller after a pay request. */
public record PaymentView(
        UUID paymentId,
        String reference,
        PaymentState state,
        BigDecimal billAmount,
        BigDecimal serviceFee,
        BigDecimal totalAmount,
        String failureReason,
        String billerReference,
        LocalDateTime createdAt
) {

    public PaymentView {
        Objects.requireNonNull(paymentId, "paymentId");
        Objects.requireNonNull(reference, "reference");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(billAmount, "billAmount");
        Objects.requireNonNull(serviceFee, "serviceFee");
        Objects.requireNonNull(totalAmount, "totalAmount");
        Objects.requireNonNull(createdAt, "createdAt");
    }

    /** Projects a payment entity onto the response returned to callers. */
    public static PaymentView from(Payment payment) {
        Objects.requireNonNull(payment, "payment");

        return new PaymentView(
                payment.getPaymentId(),
                payment.getReference(),
                payment.getState(),
                payment.getBillAmount(),
                payment.getServiceFee(),
                payment.getTotalAmount(),
                payment.getFailureReason(),
                payment.getBillerReference(),
                payment.getCreatedAt()
        );
    }
}
