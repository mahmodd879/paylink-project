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
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

@Entity
@Table(
        name = "biller_input_field",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_biller_input_field_service_name",
                columnNames = {"service_id", "field_name"}
        ),
        indexes = @Index(
                name = "idx_biller_input_field_service_id",
                columnList = "service_id"
        )
)
public class BillerInputField {
    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id", nullable = false)
    private BillerService service;

    @Column(name = "field_name", nullable = false, length = 50)
    private String fieldName;

    @Column(name = "label", nullable = false, length = 100)
    private String label;

    @Column(name = "data_type", nullable = false, length = 15)
    private String dataType;

    @Column(name = "is_required", nullable = false)
    private boolean required;

    @Column(name = "validation_regex", length = 255)
    private String validationRegex;

    protected BillerInputField() {
        // Required by JPA
    }

    public BillerInputField(
            UUID id,
            BillerService service,
            String fieldName,
            String label,
            String dataType,
            boolean required,
            String validationRegex
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.service = Objects.requireNonNull(service, "service");
        this.fieldName = requireText(fieldName, "fieldName", 50);
        this.label = requireText(label, "label", 100);
        this.dataType = requireText(dataType, "dataType", 15);

        if (validationRegex != null) {
            if (validationRegex.length() > 255) {
                throw new IllegalArgumentException(
                        "Validation regex exceeds 255 characters"
                );
            }
            Pattern.compile(validationRegex);
        }

        this.required = required;
        this.validationRegex = validationRegex;
    }

    private static String requireText(
            String value,
            String fieldName,
            int maxLength
    ) {
        if (value == null || value.isBlank() || value.length() > maxLength) {
            throw new IllegalArgumentException(
                    "Invalid input field " + fieldName
            );
        }
        return value;
    }

    public UUID getId() {
        return id;
    }

    public BillerService getService() {
        return service;
    }

    public String getFieldName() {
        return fieldName;
    }

    public String getLabel() {
        return label;
    }

    public String getDataType() {
        return dataType;
    }

    public boolean isRequired() {
        return required;
    }

    public String getValidationRegex() {
        return validationRegex;
    }
}