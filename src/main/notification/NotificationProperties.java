package com.paylink.paylink.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * FR-23: a failed notification is retried up to 3 times (so 4 attempts
 * in total) before it is marked UNDELIVERED.
 */
@ConfigurationProperties(prefix = "paylink.notification")
public record NotificationProperties(
        @DefaultValue("3") int maxRetries,
        @DefaultValue("0") long retryDelayMs
) {

    public NotificationProperties {
        if (maxRetries < 0) {
            throw new IllegalArgumentException(
                    "max-retries cannot be negative"
            );
        }

        if (retryDelayMs < 0) {
            throw new IllegalArgumentException(
                    "retry-delay-ms cannot be negative"
            );
        }
    }
}
