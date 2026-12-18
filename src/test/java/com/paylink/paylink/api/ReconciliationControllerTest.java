package com.paylink.paylink.api;

import com.paylink.paylink.reconciliation.ReconciliationService;
import com.paylink.paylink.reconciliation.SettlementCsvParser.SettlementFileParsingException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.paylink.reconciliation.ReconciliationDifferenceType;
import com.paylink.paylink.reconciliation.ReconciliationItem;
import com.paylink.paylink.reconciliation.ReconciliationReport;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.io.IOException;
import org.springframework.web.multipart.MultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;

import java.io.Reader;
import java.nio.charset.StandardCharsets;

import static org.mockito.ArgumentMatchers.eq;
class ReconciliationControllerTest {

    private static final String BILLER_CODE = "ELEC-01";
    private static final String SETTLEMENT_DATE = "2026-12-16";
    private static final String PARSING_MESSAGE =
            "Invalid settlement file at line 2: Invalid bill_amount: abc";

    private final ReconciliationService service =
            mock(ReconciliationService.class);

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders
                .standaloneSetup(new ReconciliationController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    @Test
    void malformedFile_shouldReturn400WithParsingMessage()
            throws Exception {
        when(service.reconcileCsvAndSave(
                any(),
                any(),
                any()
        )).thenThrow(new SettlementFileParsingException(PARSING_MESSAGE));

        mvc.perform(multipart("/api/v1/reconciliation")
                        .file("file", "payment_reference,bill_amount\nPAY-1,abc"
                                .getBytes())
                        .param("billerCode", BILLER_CODE)
                        .param("settlementDate", SETTLEMENT_DATE)
                        .contentType(MediaType.MULTIPART_FORM_DATA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(PARSING_MESSAGE));
    }
    @Test
void findReportById_shouldReturnSavedReportAndItems() throws Exception {
    UUID reportId = UUID.fromString(
            "00000000-0000-0000-0000-000000000120"
    );
    UUID paymentId = UUID.fromString(
            "00000000-0000-0000-0000-000000000121"
    );
    LocalDate settlementDate = LocalDate.of(2026, 12, 16);

    ReconciliationReport report = new ReconciliationReport(
            reportId,
            "ELEC-01",
            settlementDate,
            "GENERATED",
            LocalDateTime.of(2026, 12, 16, 12, 0)
    );
    report.addItem(new ReconciliationItem(
            paymentId,
            "PAY-FAILED-901",
            ReconciliationDifferenceType.STATUS_MISMATCH,
            true
    ));

    when(service.findReportById(reportId)).thenReturn(report);

    mvc.perform(get(
                    "/api/v1/reconciliation/reports/{reportId}",
                    reportId
            ))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(reportId.toString()))
            .andExpect(jsonPath("$.billerCode").value("ELEC-01"))
            .andExpect(jsonPath("$.settlementDate")
                    .value("2026-12-16"))
            .andExpect(jsonPath("$.items.length()").value(1))
            .andExpect(jsonPath("$.items[0].paymentId")
                    .value(paymentId.toString()))
            .andExpect(jsonPath("$.items[0].differenceType")
                    .value("STATUS_MISMATCH"))
            .andExpect(jsonPath("$.items[0].requiresManualReview")
                    .value(true));

    verify(service).findReportById(reportId);
}
@Test
void findReportById_unknownId_shouldReturn404() throws Exception {
    UUID reportId = UUID.fromString(
            "00000000-0000-0000-0000-000000000130"
    );

    when(service.findReportById(reportId)).thenThrow(
            new IllegalArgumentException(
                    "Reconciliation report not found: " + reportId
            )
    );

    mvc.perform(get(
                    "/api/v1/reconciliation/reports/{reportId}",
                    reportId
            ))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message")
                    .value("Reconciliation report not found: " + reportId));
}
    @Test
    void unreadableFile_shouldReturnParsingErrorAndNotCallService()
            throws Exception {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getInputStream()).thenThrow(
                new IOException("disk read failed")
        );

        ReconciliationController controller =
                new ReconciliationController(service);

        SettlementFileParsingException exception = assertThrows(
                SettlementFileParsingException.class,
                () -> controller.reconcile(
                        "ELEC-01",
                        LocalDate.of(2026, 12, 16),
                        file
                )
        );

        assertEquals(
                "Could not read settlement file: disk read failed",
                exception.getMessage()
        );
        verifyNoInteractions(service);
    }
    @Test
    void uploadValidFile_shouldReturnCreatedReport() throws Exception {
        LocalDate settlementDate = LocalDate.parse(SETTLEMENT_DATE);
        UUID reportId = UUID.fromString(
                "00000000-0000-0000-0000-000000000140"
        );

        ReconciliationReport report = new ReconciliationReport(
                reportId,
                BILLER_CODE,
                settlementDate,
                "GENERATED",
                LocalDateTime.of(2026, 12, 16, 12, 0)
        );

        when(service.reconcileCsvAndSave(
                eq(BILLER_CODE),
                eq(settlementDate),
                any(Reader.class)
        )).thenReturn(report);

        byte[] content = (
                "payment_reference,bill_amount\n"
                        + "PAY-1,100.00\n"
        ).getBytes(StandardCharsets.UTF_8);

        mvc.perform(multipart("/api/v1/reconciliation")
                        .file("file", content)
                        .param("billerCode", BILLER_CODE)
                        .param("settlementDate", SETTLEMENT_DATE)
                        .contentType(MediaType.MULTIPART_FORM_DATA))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(reportId.toString()))
                .andExpect(jsonPath("$.billerCode").value(BILLER_CODE))
                .andExpect(jsonPath("$.settlementDate")
                        .value(SETTLEMENT_DATE))
                .andExpect(jsonPath("$.items.length()").value(0));

        verify(service).reconcileCsvAndSave(
                eq(BILLER_CODE),
                eq(settlementDate),
                any(Reader.class)
        );
    }
}
