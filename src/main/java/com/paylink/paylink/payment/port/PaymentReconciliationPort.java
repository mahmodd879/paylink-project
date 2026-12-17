package com.paylink.paylink.payment.port;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

public interface PaymentReconciliationPort {

    Optional<PaymentReconciliationView> findByPaymentReference(
            String paymentReference
    );

    record PaymentReconciliationView(
            UUID paymentId,
            String paymentReference,
            String billerCode,
            BigDecimal billAmount,
            String paymentStatus
    ) {}
}