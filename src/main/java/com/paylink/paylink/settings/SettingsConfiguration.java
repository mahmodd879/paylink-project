package com.paylink.paylink.settings;

import com.paylink.paylink.audit.AuditService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SettingsConfiguration {

    @Bean
    public ConfigService configService(SettingStore store, AuditService audit) {
        return new ConfigService(store, audit);
    }
}