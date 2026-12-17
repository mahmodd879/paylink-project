package com.paylink.paylink.reconciliation;

import com.paylink.paylink.payment.port.PaymentReconciliationPort
        .PaymentReconciliationView;
import java.util.Objects;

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
}