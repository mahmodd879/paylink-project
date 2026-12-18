package com.paylink.paylink.reconciliation;

import com.paylink.paylink.payment.port.PaymentReconciliationPort;
import java.io.Reader;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReconciliationService {

    private final PaymentReconciliationPort paymentPort;
    private final ReconciliationMatcher matcher;
    private final Optional<ReconciliationReportRepository> reportRepository;

    public ReconciliationService(PaymentReconciliationPort paymentPort) {
        this(paymentPort, Optional.empty());
    }

    @Autowired
    public ReconciliationService(
            PaymentReconciliationPort paymentPort,
            ReconciliationReportRepository reportRepository
    ) {
        this(
                paymentPort,
                Optional.of(Objects.requireNonNull(
                        reportRepository,
                        "reportRepository"
                ))
        );
    }

    private ReconciliationService(
            PaymentReconciliationPort paymentPort,
            Optional<ReconciliationReportRepository> reportRepository
    ) {
        this.paymentPort = Objects.requireNonNull(paymentPort, "paymentPort");
        this.matcher = new ReconciliationMatcher();
        this.reportRepository = reportRepository;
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

    @Transactional
    public ReconciliationReport reconcileAndSave(
            String billerCode,
            LocalDate settlementDate,
            List<SettlementRecord> settlements
    ) {
        Objects.requireNonNull(billerCode, "billerCode");
        Objects.requireNonNull(settlementDate, "settlementDate");
        Objects.requireNonNull(settlements, "settlements");

        ReconciliationReport report = new ReconciliationReport(
                UUID.randomUUID(),
                billerCode,
                settlementDate,
                "GENERATED",
                LocalDateTime.now()
        );

        List<ReconciliationItem> items =
                new ArrayList<>(reconcile(settlements));

        Set<String> settlementReferences = new HashSet<>();
        for (SettlementRecord settlement : settlements) {
            settlementReferences.add(settlement.paymentReference());
        }

        List<PaymentReconciliationPort.PaymentReconciliationView> candidates =
                Objects.requireNonNull(
                        paymentPort.findSettlementCandidates(
                                billerCode,
                                settlementDate
                        ),
                        "settlementCandidates"
                );

        for (PaymentReconciliationPort.PaymentReconciliationView candidate
                : candidates) {
            Objects.requireNonNull(candidate, "settlementCandidate");

            if (billerCode.equals(candidate.billerCode())
                    && !settlementReferences.contains(
                            candidate.paymentReference()
                    )) {
                items.add(new ReconciliationItem(
                        candidate.paymentId(),
                        candidate.paymentReference(),
                        ReconciliationDifferenceType.MISSING_AT_BILLER,
                        true
                ));
            }
        }

        for (ReconciliationItem item : items) {
            report.addItem(item);
        }

        ReconciliationReportRepository repository =
                reportRepository.orElseThrow(() -> new IllegalStateException(
                        "Report repository is required to save a report"
                ));

        return repository.save(report);
    }

    @Transactional(readOnly = true)
    public ReconciliationReport findReportById(UUID reportId) {
        Objects.requireNonNull(reportId, "reportId");

        ReconciliationReportRepository repository =
                reportRepository.orElseThrow(() -> new IllegalStateException(
                        "Report repository is required to retrieve a report"
                ));

        ReconciliationReport report = repository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Reconciliation report not found: " + reportId
                ));

        // Initialize the lazy items while the transaction is open.
        report.items();

        return report;
    }

    @Transactional
    public ReconciliationReport reconcileCsvAndSave(
            String billerCode,
            LocalDate settlementDate,
            Reader reader
    ) {
        Objects.requireNonNull(reader, "reader");

        List<SettlementRecord> settlements =
                new SettlementCsvParser().parse(reader, billerCode);

        return reconcileAndSave(
                billerCode,
                settlementDate,
                settlements
        );
    }
}