package com.paylink.paylink.audit;

import com.paylink.paylink.wallet.LedgerEntry;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Entity
@Immutable
@Table(
        name = "audit_log",
        indexes = {
                @Index(
                        name = "idx_audit_ledger_entry",
                        columnList = "ledger_entry_id"
                ),
                @Index(
                        name = "idx_audit_entity",
                        columnList = "entity_type, entity_id"
                ),
                @Index(
                        name = "idx_audit_created_at",
                        columnList = "created_at"
                )
        }
)
public class AuditLog {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID auditLogId;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_type", nullable = false, length = 10,
            updatable = false)
    private AuditActorType actorType;

    @Column(name = "actor_id", nullable = false, length = 50,
            updatable = false)
    private String actorId;

    @Column(name = "action", nullable = false, length = 60,
            updatable = false)
    private String action;

    @Column(name = "entity_type", nullable = false, length = 40,
            updatable = false)
    private String entityType;

    @Column(name = "entity_id", nullable = false, length = 50,
            updatable = false)
    private String entityId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ledger_entry_id")
    private LedgerEntry ledgerEntry;

    @Column(name = "reason", nullable = false, length = 255,
            updatable = false)
    private String reason;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "details", columnDefinition = "json",
            updatable = false)
    private Map<String, Object> details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected AuditLog() {
        // Required by JPA
    }

    public AuditLog(
            UUID auditLogId,
            AuditActorType actorType,
            String actorId,
            String action,
            String entityType,
            String entityId,
            LedgerEntry ledgerEntry,
            String reason,
            Map<String, Object> details
    ) {
        this.auditLogId = Objects.requireNonNull(auditLogId);
        this.actorType = Objects.requireNonNull(actorType);

        this.actorId = validateText(actorId, 50, "Actor ID");
        this.action = validateText(action, 60, "Action");
        this.entityType = validateText(entityType, 40, "Entity type");
        this.entityId = validateText(entityId, 50, "Entity ID");
        this.reason = validateText(reason, 255, "Reason");

        this.ledgerEntry = ledgerEntry;
        this.details = copyDetails(details);
        this.createdAt = LocalDateTime.now();
    }

    private String validateText(
            String value,
            int maxLength,
            String fieldName
    ) {
        if (value == null || value.isBlank()
                || value.length() > maxLength) {
            throw new IllegalArgumentException(
                    fieldName + " must contain 1 to "
                            + maxLength + " characters"
            );
        }

        return value;
    }

    private Map<String, Object> copyDetails(
            Map<String, Object> details
    ) {
        if (details == null) {
            return null;
        }

        return Collections.unmodifiableMap(
                new LinkedHashMap<>(details)
        );
    }

    public UUID getAuditLogId() {
        return auditLogId;
    }

    public AuditActorType getActorType() {
        return actorType;
    }

    public String getActorId() {
        return actorId;
    }

    public String getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public String getEntityId() {
        return entityId;
    }

    public LedgerEntry getLedgerEntry() {
        return ledgerEntry;
    }

    public String getReason() {
        return reason;
    }

    public Map<String, Object> getDetails() {
        return details;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}