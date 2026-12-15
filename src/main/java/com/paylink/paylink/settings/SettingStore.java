package com.paylink.paylink.settings;

import java.util.Optional;

public interface SettingStore {

    Optional<String> find(String key);

    void save(String key, String value);
}