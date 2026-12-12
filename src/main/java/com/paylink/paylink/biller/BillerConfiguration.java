package com.paylink.paylink.biller;

import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(BillerProperties.class)
public class BillerConfiguration {

  @Bean
  public ElectroCoAdapter electroCoAdapter(BillerProperties props) {
    return new ElectroCoAdapter(buildClient(props.electrocoBaseUrl(), props));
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
  public BillerAdapterRegistry billerAdapterRegistry(List<BillerAdapter> adapters) {
    return new BillerAdapterRegistry(adapters);
  }

  private RestClient buildClient(String baseUrl, BillerProperties props) {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout((int) props.connectTimeout().toMillis());
    factory.setReadTimeout((int) props.readTimeout().toMillis());
    return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
  }
}
