package com.paylink.paylink.reconciliation;

import com.paylink.paylink.payment.port.PaymentReconciliationPort;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReconciliationReportLookupTest {

    @Test
    void findsReportById() {
        UUID reportId = UUID.fromString(
                "00000000-0000-0000-0000-000000000110"
        );
        ReconciliationReport report = new ReconciliationReport(
                reportId,
                "ELEC-01",
                LocalDate.of(2026, 12, 16),
                "GENERATED",
                LocalDateTime.of(2026, 12, 16, 12, 0)
        );

        ReconciliationReportRepository reportRepository =
                mock(ReconciliationReportRepository.class);
        when(reportRepository.findById(reportId))
                .thenReturn(Optional.of(report));

        ReconciliationService service = new ReconciliationService(
                mock(PaymentReconciliationPort.class),
                reportRepository
        );

        assertSame(report, service.findReportById(reportId));
        verify(reportRepository).findById(reportId);
    }

    @Test
    void missingReportIdThrowsNotFoundError() {
        UUID reportId = UUID.fromString(
                "00000000-0000-0000-0000-000000000111"
        );

        ReconciliationReportRepository reportRepository =
                mock(ReconciliationReportRepository.class);
        when(reportRepository.findById(reportId))
                .thenReturn(Optional.empty());

        ReconciliationService service = new ReconciliationService(
                mock(PaymentReconciliationPort.class),
                reportRepository
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.findReportById(reportId)
        );

        assertEquals(
                "Reconciliation report not found: " + reportId,
                exception.getMessage()
        );
    }
}