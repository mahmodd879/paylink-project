package com.paylink.paylink.payment;

import java.math.BigDecimal;
import java.util.UUID;

public record PaymentReconciliationCandidate(
        UUID paymentId,
        String paymentReference,
        String billerCode,
        BigDecimal billAmount,
        PaymentState paymentStatus
) {}