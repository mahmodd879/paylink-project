package com.paylink.paylink.biller;

import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(BillerProperties.class)
public class BillerConfiguration {

  @Bean
  @Conditional(V1ElectroCoCondition.class)
  public ElectroCoAdapter electroCoAdapter(BillerProperties props) {
    return new ElectroCoAdapter(buildClient(props.electrocoBaseUrl(), props));
  }

  @Bean
  @Conditional(V2ElectroCoCondition.class)
  public ElectroCoV2Adapter electroCoV2Adapter(BillerProperties props) {
    return new ElectroCoV2Adapter(
        buildClient(props.electrocoBaseUrl(), props),
        props.electrocoV2Secret());
  }

  @Bean
  public AquaCoAdapter aquaCoAdapter(BillerProperties props) {
    return new AquaCoAdapter(buildClient(props.aquacoBaseUrl(), props));
  }

  @Bean
  public TopUpNetAdapter topUpNetAdapter(BillerProperties props) {
    return new TopUpNetAdapter(
        buildClient(props.topupnetBaseUrl(), props), props.topupnetCallbackUrl());
  }

  @Bean
  public FiberNetAdapter fiberNetAdapter(BillerProperties props) {
    return new FiberNetAdapter(buildClient(props.fibernetBaseUrl(), props));
  }

  @Bean
  public BillerAdapterRegistry billerAdapterRegistry(List<BillerAdapter> adapters) {
    return new BillerAdapterRegistry(adapters);
  }

  private RestClient buildClient(String baseUrl, BillerProperties props) {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout((int) props.connectTimeout().toMillis());
    factory.setReadTimeout((int) props.readTimeout().toMillis());
    return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
  }

  static final class V1ElectroCoCondition implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
      String version = context.getEnvironment()
          .getProperty("paylink.biller.electroco-api-version", "v1");
      return !"v2".equalsIgnoreCase(version);
    }
  }

  static final class V2ElectroCoCondition implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
      String version = context.getEnvironment()
          .getProperty("paylink.biller.electroco-api-version", "v1");
      return "v2".equalsIgnoreCase(version);
    }
  }
}