package com.paylink.paylink.settings;

import com.paylink.paylink.audit.AuditAction;
import com.paylink.paylink.audit.AuditActorType;
import com.paylink.paylink.audit.AuditService;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class ConfigService {

    private static final String ENTITY_TYPE = "SYSTEM_SETTING";
    private static final String AUDIT_REASON = "setting updated";

    private final SettingStore store;
    private final AuditService audit;

    public ConfigService(SettingStore store, AuditService audit) {
        this.store = Objects.requireNonNull(store, "store must not be null");
        this.audit = Objects.requireNonNull(audit, "audit must not be null");
    }

    public Optional<String> findString(String key) {
        requireKey(key);
        return store.find(key);
    }

    public String getString(String key) {
        return findString(key)
                .orElseThrow(() -> new IllegalArgumentException("Setting not found: " + key));
    }

    public BigDecimal getDecimal(String key) {
        return parseDecimal(key, getString(key));
    }

    public BigDecimal getDecimal(String key, BigDecimal defaultValue) {
        return findString(key)
                .map(raw -> parseDecimal(key, raw))
                .orElse(defaultValue);
    }

    public void updateDecimal(String actorId, String key, BigDecimal value) {
        validate(key, value);

        String oldValue = store.find(key).orElse(null);
        String newValue = value.toPlainString();
        store.save(key, newValue);

        auditUpdate(actorId, key, oldValue, newValue);
    }

    private void validate(String key, BigDecimal value) {
        requireKey(key);
        Objects.requireNonNull(value, "value must not be null");
        if (value.signum() < 0) {
            throw new IllegalArgumentException("Setting " + key + " must not be negative");
        }
    }

    private void auditUpdate(String actorId, String key, String oldValue, String newValue) {
        audit.record(
                AuditActorType.STAFF,
                actorId,
                AuditAction.SETTING_UPDATED,
                ENTITY_TYPE,
                key,
                AUDIT_REASON,
                Map.of("old", String.valueOf(oldValue), "new", newValue));
    }

    private static void requireKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Setting key must not be blank");
        }
    }

    private static BigDecimal parseDecimal(String key, String raw) {
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Setting " + key + " is not a valid number: " + raw, e);
        }
    }
}