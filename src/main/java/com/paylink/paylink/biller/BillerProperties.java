package com.paylink.paylink.biller;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "paylink.biller")
public record BillerProperties(
    String electrocoBaseUrl,
    String aquacoBaseUrl,
    String topupnetBaseUrl,
    String topupnetCallbackUrl,
    Duration connectTimeout,
    Duration readTimeout,
    Integer maxConcurrentCalls,
    String electrocoApiVersion,
    String electrocoV2Secret,
    String fibernetBaseUrl) {

  public int effectiveMaxConcurrentCalls() {
    return (maxConcurrentCalls == null || maxConcurrentCalls <= 0) ? 250 : maxConcurrentCalls;
  }
}