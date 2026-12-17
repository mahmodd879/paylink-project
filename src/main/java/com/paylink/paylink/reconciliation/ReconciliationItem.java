package com.paylink.paylink.reconciliation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "reconciliation_item",
        indexes = {
                @Index(
                        name = "idx_reconciliation_item_report_id",
                        columnList = "report_id"
                ),
                @Index(
                        name = "idx_reconciliation_item_payment_id",
                        columnList = "payment_id"
                )
        }
)
public class ReconciliationItem {

    private static final String REVIEW_PENDING = "PENDING";
    private static final String REVIEW_NOT_REQUIRED = "NOT_REQUIRED";

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "report_id", nullable = false)
    private ReconciliationReport report;

    @Column(name = "payment_id")
    private UUID paymentId;

    @Column(name = "payment_reference", nullable = false, length = 40)
    private String paymentReference;

    @Column(name = "biller_reference", length = 60)
    private String billerReference;

    @Column(name = "paylink_status", length = 15)
    private String paylinkStatus;

    @Column(name = "biller_status", length = 40)
    private String billerStatus;

    @Column(name = "paylink_amount", precision = 19, scale = 2)
    private BigDecimal paylinkAmount;

    @Column(name = "biller_amount", precision = 19, scale = 2)
    private BigDecimal billerAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "difference_type", nullable = false, length = 40)
    private ReconciliationDifferenceType differenceType;

    @Column(name = "review_status", nullable = false, length = 20)
    private String reviewStatus;

    protected ReconciliationItem() {
        // Required by JPA.
    }

    public ReconciliationItem(
            UUID paymentId,
            String paymentReference,
            ReconciliationDifferenceType differenceType,
            boolean requiresManualReview
    ) {
        this.id = UUID.randomUUID();
        this.paymentId = paymentId;
        this.paymentReference = Objects.requireNonNull(
                paymentReference,
                "paymentReference"
        );
        this.differenceType = Objects.requireNonNull(
                differenceType,
                "differenceType"
        );
        this.reviewStatus = requiresManualReview
                ? REVIEW_PENDING
                : REVIEW_NOT_REQUIRED;
    }

    void attachTo(ReconciliationReport report) {
        this.report = Objects.requireNonNull(report, "report");
    }

    public UUID id() {
        return id;
    }

    public UUID reportId() {
        return report == null ? null : report.getId();
    }

    public UUID paymentId() {
        return paymentId;
    }

    public String paymentReference() {
        return paymentReference;
    }

    public String billerReference() {
        return billerReference;
    }

    public String paylinkStatus() {
        return paylinkStatus;
    }

    public String billerStatus() {
        return billerStatus;
    }

    public BigDecimal paylinkAmount() {
        return paylinkAmount;
    }

    public BigDecimal billerAmount() {
        return billerAmount;
    }

    public ReconciliationDifferenceType differenceType() {
        return differenceType;
    }

    public boolean requiresManualReview() {
        return REVIEW_PENDING.equals(reviewStatus);
    }

    public String reviewStatus() {
        return reviewStatus;
    }
}