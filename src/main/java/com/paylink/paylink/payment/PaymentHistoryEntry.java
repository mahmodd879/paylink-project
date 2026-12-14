package com.paylink.paylink.payment;

import java.time.LocalDateTime;
import java.util.Objects;

/** One step of a payment's status trail, as shown to support (FR-20). */
public record PaymentHistoryEntry(
        PaymentState fromStatus,
        PaymentState toStatus,
        String reason,
        String changedBy,
        LocalDateTime createdAt
) {

    public PaymentHistoryEntry {
        Objects.requireNonNull(toStatus, "toStatus");
        Objects.requireNonNull(changedBy, "changedBy");
        Objects.requireNonNull(createdAt, "createdAt");
    }

    /** Projects a persisted history row onto the API response. */
    public static PaymentHistoryEntry from(PaymentStatusHistory history) {
        Objects.requireNonNull(history, "history");

        return new PaymentHistoryEntry(
                history.getFromStatus(),
                history.getToStatus(),
                history.getReason(),
                history.getChangedBy(),
                history.getCreatedAt()
        );
    }
}
