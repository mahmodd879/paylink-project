package com.paylink.paylink.biller;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ElectroCoConfigurationTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withUserConfiguration(BillerConfiguration.class);

  @Test
  void shouldSelectV1ByDefault() {
    runner
        .withPropertyValues(
            "paylink.biller.electroco-base-url=http://electroco",
            "paylink.biller.aquaco-base-url=http://aquaco",
            "paylink.biller.topupnet-base-url=http://topupnet",
            "paylink.biller.topupnet-callback-url=http://callback",
            "paylink.biller.connect-timeout=3s",
            "paylink.biller.read-timeout=10s")
        .run(context -> {
          assertNull(context.getStartupFailure());
          assertInstanceOf(
              ElectroCoAdapter.class,
              context.getBean(ElectroCoAdapter.class));
        });
  }

  @Test
  void shouldSelectV2WhenConfigured() {
    runner
        .withPropertyValues(
            "paylink.biller.electroco-base-url=http://electroco",
            "paylink.biller.aquaco-base-url=http://aquaco",
            "paylink.biller.topupnet-base-url=http://topupnet",
            "paylink.biller.topupnet-callback-url=http://callback",
            "paylink.biller.connect-timeout=3s",
            "paylink.biller.read-timeout=10s",
            "paylink.biller.electroco-api-version=V2",
            "paylink.biller.electroco-v2-secret=test-secret")
        .run(context -> {
          assertNull(context.getStartupFailure());
          assertInstanceOf(
              ElectroCoV2Adapter.class,
              context.getBean(ElectroCoV2Adapter.class));
        });
  }
}
