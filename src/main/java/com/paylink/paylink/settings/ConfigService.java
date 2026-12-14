package com.paylink.paylink.settings;

import java.math.BigDecimal;
import java.util.Objects;

public class ConfigService {

    private final SettingStore store;

    public ConfigService(SettingStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    public BigDecimal getDecimal(String key) {
        String raw = store.find(key)
                .orElseThrow(() -> new IllegalArgumentException("Setting not found: " + key));
        return new BigDecimal(raw);
    }

    public void updateDecimal(String key, BigDecimal value) {
        Objects.requireNonNull(value, "value must not be null");
        if (value.signum() < 0) {
            throw new IllegalArgumentException("Setting " + key + " must not be negative");
        }
        store.save(key, value.toPlainString());
    }
}