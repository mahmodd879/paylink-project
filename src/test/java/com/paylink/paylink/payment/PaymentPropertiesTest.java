package com.paylink.paylink.payment;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PaymentPropertiesTest {

    @Test
    void idempotencyRetentionDefaultsToTwentyFourHours() {

        assertEquals(
                Duration.ofHours(24),
                new PaymentProperties().getIdempotencyRetention()
        );
    }

    @Test
    void idempotencyRetentionCanBeConfigured() {

        PaymentProperties properties = new PaymentProperties();
        properties.setIdempotencyRetention(Duration.ofHours(2));

        assertEquals(
                Duration.ofHours(2),
                properties.getIdempotencyRetention()
        );
    }
}
