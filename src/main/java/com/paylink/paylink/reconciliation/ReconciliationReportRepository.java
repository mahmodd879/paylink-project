package com.paylink.paylink.reconciliation;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationReportRepository
        extends JpaRepository<ReconciliationReport, UUID> {
}