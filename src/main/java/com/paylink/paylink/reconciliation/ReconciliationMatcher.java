package com.paylink.paylink.reconciliation;

import com.paylink.paylink.payment.port.PaymentReconciliationPort
        .PaymentReconciliationView;
import java.util.Objects;

import java.util.List;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
public class ReconciliationMatcher {

    public ReconciliationItem match(
            SettlementRecord settlement,
            PaymentReconciliationView payment
    ) {
        Objects.requireNonNull(settlement, "settlement");
        Objects.requireNonNull(payment, "payment");

        if ("FAILED".equals(payment.paymentStatus())) {
            return new ReconciliationItem(
                    payment.paymentId(),
                    payment.paymentReference(),
                    ReconciliationDifferenceType.STATUS_MISMATCH,
                    true
            );
        }

        if (settlement.billAmount().compareTo(payment.billAmount()) != 0) {
            return new ReconciliationItem(
                    payment.paymentId(),
                    payment.paymentReference(),
                    ReconciliationDifferenceType.AMOUNT_MISMATCH,
                    true
            );
        }

        return new ReconciliationItem(
                payment.paymentId(),
                payment.paymentReference(),
                ReconciliationDifferenceType.MATCHED,
                false
        );
    }
   public List<ReconciliationItem> matchAll(
        List<SettlementRecord> settlements,
        List<PaymentReconciliationView> payments
) {
    Objects.requireNonNull(settlements, "settlements");
    Objects.requireNonNull(payments, "payments");

    List<ReconciliationItem> items = new ArrayList<>();
    Set<String> matchedPaymentReferences = new HashSet<>();

    for (PaymentReconciliationView payment : payments) {
        Objects.requireNonNull(payment, "payment");
    }

    for (SettlementRecord settlement : settlements) {
        Objects.requireNonNull(settlement, "settlement");

        Optional<PaymentReconciliationView> payment = payments.stream()
                .filter(candidate ->
                        Objects.equals(
                                candidate.paymentReference(),
                                settlement.paymentReference()
                        )
                        && Objects.equals(
                                candidate.billerCode(),
                                settlement.billerCode()
                        )
                )
                .findFirst();

        if (payment.isPresent()) {
            PaymentReconciliationView matchedPayment = payment.get();
            items.add(match(settlement, matchedPayment));
            matchedPaymentReferences.add(
                    matchedPayment.paymentReference()
            );
        } else {
            items.add(new ReconciliationItem(
                    null,
                    settlement.paymentReference(),
                    ReconciliationDifferenceType.MISSING_AT_PAYLINK,
                    true
            ));
        }
    }

    for (PaymentReconciliationView payment : payments) {
        if (!matchedPaymentReferences.contains(
                payment.paymentReference()
        )) {
            items.add(new ReconciliationItem(
                    payment.paymentId(),
                    payment.paymentReference(),
                    ReconciliationDifferenceType.MISSING_AT_BILLER,
                    true
            ));
        }
    }

    return List.copyOf(items);
}
}