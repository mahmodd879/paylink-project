package com.paylink.paylink.reconciliation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.paylink.paylink.payment.port.PaymentReconciliationPort;
import com.paylink.paylink.payment.port.PaymentReconciliationPort
        .PaymentReconciliationView;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;

class ReconciliationServiceTest {

    @Test
    void failedPaymentFoundByReferenceRequiresManualReview() {
        PaymentReconciliationView payment =
                new PaymentReconciliationView(
                        UUID.fromString(
                                "00000000-0000-0000-0000-000000000001"
                        ),
                        "PAY-FAILED-001",
                        "ELEC-01",
                        new BigDecimal("352.50"),
                        "FAILED"
                );

        PaymentReconciliationPort paymentPort = reference ->
                Optional.of(payment);

        SettlementRecord settlement = new SettlementRecord(
                "PAY-FAILED-001",
                "ELEC-01",
                new BigDecimal("352.50")
        );

        List<ReconciliationItem> items =
                new ReconciliationService(paymentPort)
                        .reconcile(List.of(settlement));

        assertEquals(1, items.size());
        assertEquals(
                ReconciliationDifferenceType.STATUS_MISMATCH,
                items.get(0).differenceType()
        );
        assertTrue(items.get(0).requiresManualReview());
    }
    @Test
void settlementRecordWithoutPaylinkPaymentIsMarkedMissingAtPaylink() {
    PaymentReconciliationPort paymentPort = reference ->
            Optional.empty();

    SettlementRecord settlement = new SettlementRecord(
            "PAY-MISSING-001",
            "ELEC-01",
            new BigDecimal("100.00")
    );

    List<ReconciliationItem> items =
            new ReconciliationService(paymentPort)
                    .reconcile(List.of(settlement));

    assertEquals(1, items.size());
    assertNull(items.get(0).paymentId());
    assertEquals(
            "PAY-MISSING-001",
            items.get(0).paymentReference()
    );
    assertEquals(
            ReconciliationDifferenceType.MISSING_AT_PAYLINK,
            items.get(0).differenceType()
    );
    assertTrue(items.get(0).requiresManualReview());
}
}