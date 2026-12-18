package com.paylink.paylink.biller.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "biller_service",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_biller_service_biller_code",
                columnNames = {"biller_id", "code"}
        ),
        indexes = @Index(
                name = "idx_biller_service_biller_id",
                columnList = "biller_id"
        )
)
public class BillerService {
    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "biller_id", nullable = false)
    private Biller biller;

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "min_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal minimumAmount;

    @Column(name = "max_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal maximumAmount;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    protected BillerService() {
        // Required by JPA
    }

    public BillerService(
            UUID id,
            Biller biller,
            String code,
            String name,
            BillerAmountRange amountRange
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.biller = Objects.requireNonNull(biller, "biller");
        this.code = requireText(code, "code", 30);
        this.name = requireText(name, "name", 100);
        BillerAmountRange range =
                Objects.requireNonNull(amountRange, "amountRange");
        this.minimumAmount = range.minimumAmount();
        this.maximumAmount = range.maximumAmount();
        this.active = true;
    }

    public void disable() {
        this.active = false;
    }

    private static String requireText(
            String value,
            String fieldName,
            int maxLength
    ) {
        if (value == null || value.isBlank() || value.length() > maxLength) {
            throw new IllegalArgumentException(
                    "Invalid service " + fieldName
            );
        }
        return value;
    }
    public void update(String name, BillerAmountRange amountRange) {
    this.name = requireText(name, "name", 100);
    BillerAmountRange range =
            Objects.requireNonNull(amountRange, "amountRange");
    this.minimumAmount = range.minimumAmount();
    this.maximumAmount = range.maximumAmount();
}

    public UUID getId() {
        return id;
    }

    public Biller getBiller() {
        return biller;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getMinimumAmount() {
        return minimumAmount;
    }

    public BigDecimal getMaximumAmount() {
        return maximumAmount;
    }

    public boolean isActive() {
        return active;
    }
}