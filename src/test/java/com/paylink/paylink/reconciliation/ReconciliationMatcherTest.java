package com.paylink.paylink.reconciliation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.paylink.paylink.payment.port.PaymentReconciliationPort
        .PaymentReconciliationView;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;



class ReconciliationMatcherTest {

    @Test
    void failedPaymentPresentInSettlementRequiresManualReview() {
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

        SettlementRecord settlement = new SettlementRecord(
                "PAY-FAILED-001",
                "ELEC-01",
                new BigDecimal("352.50")
        );

        ReconciliationItem item = new ReconciliationMatcher().match(
                settlement,
                payment
        );

        assertEquals(
                ReconciliationDifferenceType.STATUS_MISMATCH,
                item.differenceType()
        );
        assertTrue(item.requiresManualReview());
    }
    
    @Test
void differentBillAmountRequiresManualReview() {
    PaymentReconciliationView payment =
            new PaymentReconciliationView(
                    UUID.fromString(
                            "00000000-0000-0000-0000-000000000002"
                    ),
                    "PAY-002",
                    "ELEC-01",
                    new BigDecimal("352.50"),
                    "COMPLETED"
            );

    SettlementRecord settlement = new SettlementRecord(
            "PAY-002",
            "ELEC-01",
            new BigDecimal("353.50")
    );

    ReconciliationItem item = new ReconciliationMatcher().match(
            settlement,
            payment
    );

    assertEquals(
            ReconciliationDifferenceType.AMOUNT_MISMATCH,
            item.differenceType()
    );
    assertTrue(item.requiresManualReview());
}

@Test
void completedPaymentWithSameAmountIsMatched() {
    PaymentReconciliationView payment =
            new PaymentReconciliationView(
                    UUID.fromString(
                            "00000000-0000-0000-0000-000000000003"
                    ),
                    "PAY-003",
                    "ELEC-01",
                    new BigDecimal("352.50"),
                    "COMPLETED"
            );

    SettlementRecord settlement = new SettlementRecord(
            "PAY-003",
            "ELEC-01",
            new BigDecimal("352.5")
    );

    ReconciliationItem item = new ReconciliationMatcher().match(
            settlement,
            payment
    );

    assertEquals(
            ReconciliationDifferenceType.MATCHED,
            item.differenceType()
    );
    assertFalse(item.requiresManualReview());
}

}