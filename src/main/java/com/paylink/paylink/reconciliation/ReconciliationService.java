package com.paylink.paylink.reconciliation;

import com.paylink.paylink.payment.port.PaymentReconciliationPort;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;

@Service
public class ReconciliationService {

    private final PaymentReconciliationPort paymentPort;
    private final ReconciliationMatcher matcher;

    public ReconciliationService(PaymentReconciliationPort paymentPort) {
        this.paymentPort = Objects.requireNonNull(
                paymentPort,
                "paymentPort"
        );
        this.matcher = new ReconciliationMatcher();
    }

    public List<ReconciliationItem> reconcile(
            List<SettlementRecord> settlements
    ) {
        Objects.requireNonNull(settlements, "settlements");

        List<ReconciliationItem> items = new ArrayList<>();

        for (SettlementRecord settlement : settlements) {
            Objects.requireNonNull(settlement, "settlement");

           paymentPort.findByPaymentReference(
                    settlement.paymentReference()
        ).ifPresentOrElse(
                    payment -> items.add(matcher.match(settlement, payment)),
        () -> items.add(new ReconciliationItem(
                null,
                settlement.paymentReference(),
                ReconciliationDifferenceType.MISSING_AT_PAYLINK,
                true
        ))
        );
        }

        return List.copyOf(items);
    }
}