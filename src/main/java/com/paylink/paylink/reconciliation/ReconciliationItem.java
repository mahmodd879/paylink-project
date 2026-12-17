package com.paylink.paylink.reconciliation;

import java.util.UUID;

public record ReconciliationItem(
        UUID paymentId,
        String paymentReference,
        ReconciliationDifferenceType differenceType,
        boolean requiresManualReview
) {}