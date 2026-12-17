package com.paylink.paylink.api;

import com.paylink.paylink.reconciliation.ReconciliationDifferenceType;
import com.paylink.paylink.reconciliation.ReconciliationItem;
import com.paylink.paylink.reconciliation.ReconciliationReport;
import com.paylink.paylink.reconciliation.ReconciliationService;
import com.paylink.paylink.reconciliation.SettlementCsvParser.SettlementFileParsingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@RestController
@RequestMapping("/api/v1/reconciliation")
@Tag(name = "Reconciliation")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;

    public ReconciliationController(
            ReconciliationService reconciliationService) {
        this.reconciliationService = Objects.requireNonNull(
                reconciliationService,
                "reconciliationService");
    }

    @GetMapping("/reports/{reportId}")
    @Operation(summary = "Retrieve a reconciliation report and its items")
    public ReconciliationReportResponse findReportById(
            @PathVariable UUID reportId) {
        return toResponse(reconciliationService.findReportById(reportId));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Upload a biller settlement CSV and generate a report", description = "The provisional CSV format uses "
            + "payment_reference and bill_amount columns.")
    public ReconciliationReportResponse reconcile(
            @RequestParam("billerCode") String billerCode,
            @RequestParam("settlementDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate settlementDate,
            @RequestPart("file") MultipartFile file) {
        Objects.requireNonNull(file, "file");

        try (Reader reader = new InputStreamReader(
                file.getInputStream(),
                StandardCharsets.UTF_8)) {
            ReconciliationReport report = reconciliationService.reconcileCsvAndSave(
                    billerCode,
                    settlementDate,
                    reader);

            return toResponse(report);
        } catch (IOException exception) {
            throw new SettlementFileParsingException(
                    "Could not read settlement file: "
                            + exception.getMessage(),
                    exception);
        }
    }

    private ReconciliationReportResponse toResponse(
            ReconciliationReport report) {
        List<ReconciliationItemResponse> items = report.items().stream()
                .map(this::toResponse)
                .toList();

        return new ReconciliationReportResponse(
                report.getId(),
                report.billerCode(),
                report.settlementDate(),
                report.status(),
                report.generatedAt(),
                items);
    }

    private ReconciliationItemResponse toResponse(
            ReconciliationItem item) {
        return new ReconciliationItemResponse(
                item.paymentId(),
                item.paymentReference(),
                item.differenceType(),
                item.requiresManualReview());
    }

    public record ReconciliationReportResponse(
            UUID id,
            String billerCode,
            LocalDate settlementDate,
            String status,
            LocalDateTime generatedAt,
            List<ReconciliationItemResponse> items) {
    }

    public record ReconciliationItemResponse(
            UUID paymentId,
            String paymentReference,
            ReconciliationDifferenceType differenceType,
            boolean requiresManualReview) {
    }
}