package com.paylink.paylink.reconciliation;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "reconciliation_report",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_reconciliation_report_biller_date",
                columnNames = {"biller_code", "settlement_date"}
        )
)
public class ReconciliationReport {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "biller_code", nullable = false, length = 100)
    private String billerCode;

    @Column(name = "settlement_date", nullable = false)
    private LocalDate settlementDate;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "generated_at", nullable = false)
    private LocalDateTime generatedAt;

    @OneToMany(
            mappedBy = "report",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<ReconciliationItem> items = new ArrayList<>();

    protected ReconciliationReport() {
        // Required by JPA.
    }

    public ReconciliationReport(
            UUID id,
            String billerCode,
            LocalDate settlementDate,
            String status,
            LocalDateTime generatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.billerCode = Objects.requireNonNull(billerCode, "billerCode");
        this.settlementDate = Objects.requireNonNull(
                settlementDate,
                "settlementDate"
        );
        this.status = Objects.requireNonNull(status, "status");
        this.generatedAt = Objects.requireNonNull(generatedAt, "generatedAt");
    }

    public void addItem(ReconciliationItem item) {
        ReconciliationItem checkedItem = Objects.requireNonNull(item, "item");
        checkedItem.attachTo(this);
        items.add(checkedItem);
    }

    public UUID getId() {
        return id;
    }

    public String billerCode() {
        return billerCode;
    }

    public LocalDate settlementDate() {
        return settlementDate;
    }

    public String status() {
        return status;
    }

    public LocalDateTime generatedAt() {
        return generatedAt;
    }

    public List<ReconciliationItem> items() {
        return List.copyOf(items);
    }
}