package com.paylink.paylink.settings;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class InMemorySettingStore implements SettingStore {

    private final Map<String, String> data = new HashMap<>();

    @Override
    public Optional<String> find(String key) {
        return Optional.ofNullable(data.get(key));
    }

    @Override
    public void save(String key, String value) {
        data.put(key, value);
    }
}