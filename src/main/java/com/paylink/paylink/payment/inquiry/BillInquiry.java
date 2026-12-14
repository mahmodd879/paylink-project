package com.paylink.paylink.payment.inquiry;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * A saved bill inquiry (FR-8). It captures the amount the customer saw and
 * the five-minute validity window. It never moves money by itself.
 */
@Entity
@Table(
        name = "bill_inquiry",
        indexes = {
                @Index(
                        name = "idx_bill_inquiry_customer_id",
                        columnList = "customer_id"
                ),
                @Index(
                        name = "idx_bill_inquiry_expires_at",
                        columnList = "expires_at"
                )
        }
)
public class BillInquiry {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID inquiryId;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Column(name = "service_id", nullable = false, updatable = false)
    private UUID serviceId;

    /**
     * The biller that answered this inquiry. Saved so a retry can route the
     * status question back to the same biller without guessing.
     */
    @Column(name = "biller_code", length = 20, updatable = false)
    private String billerCode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "input_values", nullable = false, updatable = false)
    private Map<String, String> inputValues;

    @Column(
            name = "bill_amount",
            nullable = false,
            precision = 19,
            scale = 2,
            updatable = false
    )
    private BigDecimal billAmount;

    @Column(
            name = "service_fee",
            nullable = false,
            precision = 19,
            scale = 2,
            updatable = false
    )
    private BigDecimal serviceFee;

    @Column(
            name = "total_amount",
            nullable = false,
            precision = 19,
            scale = 2,
            updatable = false
    )
    private BigDecimal totalAmount;

    @Column(name = "provider_reference", length = 60)
    private String providerReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private BillInquiryStatus status;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected BillInquiry() {
        // Required by JPA
    }

    public BillInquiry(
            UUID inquiryId,
            UUID customerId,
            UUID serviceId,
            String billerCode,
            Map<String, String> inputValues,
            BillAmounts amounts,
            String providerReference,
            LocalDateTime createdAt,
            LocalDateTime expiresAt
    ) {
        this.inquiryId = Objects.requireNonNull(inquiryId, "inquiryId");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.serviceId = Objects.requireNonNull(serviceId, "serviceId");

        this.billerCode = Objects.requireNonNull(billerCode, "billerCode");

        if (billerCode.isBlank()) {
            throw new IllegalArgumentException(
                    "Biller code cannot be blank"
            );
        }

        this.inputValues = Map.copyOf(
                Objects.requireNonNull(inputValues, "inputValues")
        );

        BillAmounts checked = Objects.requireNonNull(amounts, "amounts");
        this.billAmount = checked.billAmount();
        this.serviceFee = checked.serviceFee();
        this.totalAmount = checked.totalAmount();

        this.providerReference = Objects.requireNonNull(
                providerReference,
                "providerReference"
        );

        if (providerReference.isBlank()) {
            throw new IllegalArgumentException(
                    "Provider reference cannot be blank"
            );
        }

        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");

        if (!expiresAt.isAfter(createdAt)) {
            throw new IllegalArgumentException(
                    "Inquiry expiry must be after creation time"
            );
        }

        this.status = BillInquiryStatus.ACTIVE;
    }

    public void markUsed() {
        transitionTo(BillInquiryStatus.USED);
    }

    public void markExpired() {
        transitionTo(BillInquiryStatus.EXPIRED);
    }

    public boolean isExpiredAt(LocalDateTime now) {
        return !Objects.requireNonNull(now, "now").isBefore(expiresAt);
    }

    private void transitionTo(BillInquiryStatus target) {
        if (status != BillInquiryStatus.ACTIVE) {
            throw new IllegalStateException(
                    "Only active inquiries can change status"
            );
        }

        this.status = target;
    }

    public UUID getInquiryId() {
        return inquiryId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getServiceId() {
        return serviceId;
    }

    public String getBillerCode() {
        return billerCode;
    }

    public Map<String, String> getInputValues() {
        return inputValues;
    }

    public BigDecimal getBillAmount() {
        return billAmount;
    }

    public BigDecimal getServiceFee() {
        return serviceFee;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getProviderReference() {
        return providerReference;
    }

    public BillInquiryStatus getStatus() {
        return status;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
