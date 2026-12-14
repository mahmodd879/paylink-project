package com.paylink.paylink.settings;

import java.math.BigDecimal;
import java.util.Objects;

public class ConfigService {

    private final SettingStore store;

    public ConfigService(SettingStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    public BigDecimal getDecimal(String key) {
        requireKey(key);
        String raw = store.find(key)
                .orElseThrow(() -> new IllegalArgumentException("Setting not found: " + key));
        return parseDecimal(key, raw);
    }

    public void updateDecimal(String key, BigDecimal value) {
        requireKey(key);
        Objects.requireNonNull(value, "value must not be null");
        if (value.signum() < 0) {
            throw new IllegalArgumentException("Setting " + key + " must not be negative");
        }
        store.save(key, value.toPlainString());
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