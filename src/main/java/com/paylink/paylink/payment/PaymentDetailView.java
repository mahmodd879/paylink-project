package com.paylink.paylink.payment;

import java.util.List;
import java.util.Objects;

/** A payment plus its complete status history (FR-20). */
public record PaymentDetailView(
        PaymentView payment,
        List<PaymentHistoryEntry> history
) {

    public PaymentDetailView {
        Objects.requireNonNull(payment, "payment");
        Objects.requireNonNull(history, "history");
        history = List.copyOf(history);
    }
}
