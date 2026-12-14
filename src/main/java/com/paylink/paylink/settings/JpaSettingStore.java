package com.paylink.paylink.settings;

import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class JpaSettingStore implements SettingStore {

    private final SystemSettingRepository repository;

    public JpaSettingStore(SystemSettingRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<String> find(String key) {
        return repository.findById(key).map(SystemSetting::getValue);
    }

    @Override
    public void save(String key, String value) {
        SystemSetting setting = repository.findById(key)
                .orElseGet(() -> new SystemSetting(key, value));
        setting.changeValue(value);
        repository.save(setting);
    }
}