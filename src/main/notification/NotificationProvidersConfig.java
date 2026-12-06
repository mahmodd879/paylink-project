package com.paylink.paylink.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class NotificationProvidersConfig {

    @Bean
    public MockNotificationProvider smsProvider(
            @Value("${paylink.notification.sms.fail:false}") boolean fail
    ) {
        return new MockNotificationProvider(NotificationChannel.SMS, fail);
    }

    @Bean
    public MockNotificationProvider emailProvider(
            @Value("${paylink.notification.email.fail:false}") boolean fail
    ) {
        return new MockNotificationProvider(NotificationChannel.EMAIL, fail);
    }

    @Bean
    public MockNotificationProvider pushProvider(
            @Value("${paylink.notification.push.fail:false}") boolean fail
    ) {
        return new MockNotificationProvider(NotificationChannel.PUSH, fail);
    }
}
