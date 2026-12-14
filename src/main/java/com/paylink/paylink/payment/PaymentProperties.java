package com.paylink.paylink.payment;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/** Configuration for the payment module. */
@ConfigurationProperties(prefix = "paylink.payment")
public class PaymentProperties {

    /** How long a saved bill inquiry stays valid for payment. */
    private Duration inquiryValidity = Duration.ofMinutes(5);

    /** Delays before each status check of an UNKNOWN payment (FR-13). */
    private List<Duration> retryDelays = List.of(
            Duration.ofMinutes(1),
            Duration.ofMinutes(5),
            Duration.ofMinutes(15)
    );

    /**
     * How long an idempotency key can replay its original payment (FR-10,
     * Q-09). After this window the key is rejected with HTTP 409 and the
     * original payment row is kept as the financial record.
     */
    private Duration idempotencyRetention = Duration.ofHours(24);

    public Duration getInquiryValidity() {
        return inquiryValidity;
    }

    public void setInquiryValidity(Duration inquiryValidity) {
        this.inquiryValidity = inquiryValidity;
    }

    public List<Duration> getRetryDelays() {
        return retryDelays;
    }

    public void setRetryDelays(List<Duration> retryDelays) {
        this.retryDelays = List.copyOf(retryDelays);
    }

    public Duration getIdempotencyRetention() {
        return idempotencyRetention;
    }

    public void setIdempotencyRetention(Duration idempotencyRetention) {
        this.idempotencyRetention = Objects.requireNonNull(
                idempotencyRetention,
                "idempotencyRetention"
        );
    }

    /** Validates the configured delays and exposes them as a schedule. */
    public RetrySchedule retrySchedule() {
        return new RetrySchedule(retryDelays);
    }
}
