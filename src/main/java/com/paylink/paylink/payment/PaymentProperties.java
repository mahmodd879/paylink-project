package com.paylink.paylink.payment;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Configuration for the payment module. */
@ConfigurationProperties(prefix = "paylink.payment")
public class PaymentProperties {

    /** How long a saved bill inquiry stays valid for payment. */
    private Duration inquiryValidity = Duration.ofMinutes(5);

    public Duration getInquiryValidity() {
        return inquiryValidity;
    }

    public void setInquiryValidity(Duration inquiryValidity) {
        this.inquiryValidity = inquiryValidity;
    }
}
