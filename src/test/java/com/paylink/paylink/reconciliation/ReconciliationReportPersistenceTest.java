package com.paylink.paylink.reconciliation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ReconciliationReportPersistenceTest {

    @Autowired
    private ReconciliationReportRepository reports;

    @Test
    void savesReportWithLinkedDiscrepancyItem() {
        UUID reportId = UUID.fromString(
                "00000000-0000-0000-0000-000000000701"
        );
        UUID paymentId = UUID.fromString(
                "00000000-0000-0000-0000-000000000702"
        );

        ReconciliationReport report = new ReconciliationReport(
                reportId,
                "ELEC-01",
                LocalDate.of(2026, 12, 16),
                "GENERATED",
                LocalDateTime.of(2026, 12, 16, 12, 0)
        );

        report.addItem(new ReconciliationItem(
                paymentId,
                "PAY-FAILED-001",
                ReconciliationDifferenceType.STATUS_MISMATCH,
                true
        ));

        reports.saveAndFlush(report);

        ReconciliationReport saved =
                reports.findById(reportId).orElseThrow();

        assertEquals("ELEC-01", saved.billerCode());
        assertEquals(1, saved.items().size());
        assertEquals(paymentId, saved.items().get(0).paymentId());
        assertEquals(
                ReconciliationDifferenceType.STATUS_MISMATCH,
                saved.items().get(0).differenceType()
        );
        assertTrue(saved.items().get(0).requiresManualReview());
        assertEquals(reportId, saved.items().get(0).reportId());
    }
}