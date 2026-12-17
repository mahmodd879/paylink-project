package com.paylink.paylink.payment.port;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import java.time.LocalDate;
import java.util.List;
public interface PaymentReconciliationPort {

    Optional<PaymentReconciliationView> findByPaymentReference(
            String paymentReference
    );

  List<PaymentReconciliationView> findSettlementCandidates(
        String billerCode,
        LocalDate settlementDate
);
    record PaymentReconciliationView(
            UUID paymentId,
            String paymentReference,
            String billerCode,
            BigDecimal billAmount,
            String paymentStatus
    ) {}
}