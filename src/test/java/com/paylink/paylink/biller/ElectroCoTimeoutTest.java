package com.paylink.paylink.biller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;

import java.io.IOException;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ElectroCoTimeoutTest {

  private MockRestServiceServer server;
  private ElectroCoAdapter adapter;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://electroco-mock:8081");
    server = MockRestServiceServer.bindTo(builder).build();
    adapter = new ElectroCoAdapter(builder.build());
  }

  @Test
  void shouldReturnTimeoutWhenBillerDoesNotAnswerInTime() {
    server.expect(requestTo("http://electroco-mock:8081/api/v1/payments"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(request -> {
          throw new IOException("Read timed out");
        });

    BillerPaymentResult result =
        adapter.pay(new BillerPaymentRequest("PAY-T1", "MTR-101", new BigDecimal("350.00")));

    assertEquals(BillerPaymentResult.BillerOutcomeStatus.TIMEOUT, result.status());
    server.verify();
  }
}
