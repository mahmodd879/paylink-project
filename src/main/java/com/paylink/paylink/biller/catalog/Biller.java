package com.paylink.paylink.biller.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "biller",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_biller_code",
                columnNames = "code"
        )
)
public class Biller {
    public enum Protocol {
        REST_JSON,
        SOAP_XML,
        ASYNC_REST,
        BATCH_CSV
    }

    public enum Status {
        ACTIVE,
        DISABLED
    }

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "protocol", nullable = false, length = 15)
    private Protocol protocol;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private Status status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Biller() {
        // Required by JPA
    }

    public Biller(
            UUID id,
            String code,
            String name,
            Protocol protocol,
            LocalDateTime now
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.code = requireText(code, "code", 30);
        this.name = requireText(name, "name", 100);
        this.protocol = Objects.requireNonNull(protocol, "protocol");
        this.status = Status.ACTIVE;
        this.createdAt = Objects.requireNonNull(now, "now");
        this.updatedAt = now;
    }

    public void rename(String name, LocalDateTime now) {
        this.name = requireText(name, "name", 100);
        this.updatedAt = Objects.requireNonNull(now, "now");
    }

    public void disable(LocalDateTime now) {
        this.status = Status.DISABLED;
        this.updatedAt = Objects.requireNonNull(now, "now");
    }

    private static String requireText(
            String value,
            String fieldName,
            int maxLength
    ) {
        if (value == null || value.isBlank() || value.length() > maxLength) {
            throw new IllegalArgumentException(
                    "Invalid biller " + fieldName
            );
        }
        return value;
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public Protocol getProtocol() {
        return protocol;
    }

    public Status getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}