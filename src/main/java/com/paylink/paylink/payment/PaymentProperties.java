package com.paylink.paylink.payment;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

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

    /** Validates the configured delays and exposes them as a schedule. */
    public RetrySchedule retrySchedule() {
        return new RetrySchedule(retryDelays);
    }
}
