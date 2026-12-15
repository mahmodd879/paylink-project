package com.paylink.paylink.biller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadGateway;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class FiberNetAdapterTest {

  private MockRestServiceServer server;
  private FiberNetAdapter adapter;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://fibernet-mock:8094");
    server = MockRestServiceServer.bindTo(builder).build();
    adapter = new FiberNetAdapter(builder.build());
  }

  @Test
  void shouldReturnDueBillOnInquiry() {
    server.expect(requestTo("http://fibernet-mock:8094/api/v1/subscribers/FBR-500/bill"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("""
            {"subscriberName":"Sara Ali","amountDue":240.00,"due":true}
            """, MediaType.APPLICATION_JSON));

    BillInquiryResult result = adapter.inquire("FBR-500");

    assertEquals(BillerCode.FIBERNET, result.billerCode());
    assertEquals("FBR-500", result.subscriberAccount());
    assertEquals("Sara Ali", result.subscriberName());
    assertEquals(new BigDecimal("240.00"), result.amountDue());
    assertTrue(result.due());
    server.verify();
  }

  @Test
  void shouldReturnNoBillDueWhenNotDue() {
    server.expect(requestTo("http://fibernet-mock:8094/api/v1/subscribers/FBR-000/bill"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("""
            {"subscriberName":"Sara Ali","amountDue":0,"due":false}
            """, MediaType.APPLICATION_JSON));

    BillInquiryResult result = adapter.inquire("FBR-000");

    assertFalse(result.due());
    assertEquals(BigDecimal.ZERO, result.amountDue());
    server.verify();
  }

  @Test
  void shouldReturnSucceededOnSuccessfulPayment() {
    server.expect(requestTo("http://fibernet-mock:8094/api/v1/payments"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().json("""
            {"paymentReference":"PAY-FBR-1","accountNumber":"FBR-500","amount":240.00}
            """))
        .andRespond(withSuccess("""
            {"billerTransactionId":"FBR-TX-777","status":"SUCCEEDED"}
            """, MediaType.APPLICATION_JSON));

    BillerPaymentResult result =
        adapter.pay(new BillerPaymentRequest("PAY-FBR-1", "FBR-500", new BigDecimal("240.00")));

    assertEquals(BillerPaymentResult.BillerOutcomeStatus.SUCCEEDED, result.status());
    assertEquals("FBR-TX-777", result.billerTransactionId());
    assertNull(result.errorCode());
    server.verify();
  }

  @Test
  void shouldReturnFailedWhenBillerRejectsPayment() {
    server.expect(requestTo("http://fibernet-mock:8094/api/v1/payments"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withBadGateway().contentType(MediaType.APPLICATION_JSON).body("""
            {"errorCode":"SUSPENDED_LINE","message":"Subscriber line is suspended"}
            """));

    BillerPaymentResult result =
        adapter.pay(new BillerPaymentRequest("PAY-FBR-2", "FBR-500", new BigDecimal("240.00")));

    assertEquals(BillerPaymentResult.BillerOutcomeStatus.FAILED, result.status());
    assertEquals("SUSPENDED_LINE", result.errorCode());
    assertEquals("Subscriber line is suspended", result.errorMessage());
    server.verify();
  }

  @Test
  void shouldReturnTimeoutOnNetworkFailure() {
    server.expect(requestTo("http://fibernet-mock:8094/api/v1/payments"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withException(new IOException("Read timed out")));

    BillerPaymentResult result =
        adapter.pay(new BillerPaymentRequest("PAY-FBR-3", "FBR-500", new BigDecimal("240.00")));

    assertEquals(BillerPaymentResult.BillerOutcomeStatus.TIMEOUT, result.status());
    server.verify();
  }

  @Test
  void shouldQueryPaymentStatus() {
    server.expect(requestTo("http://fibernet-mock:8094/api/v1/payments/PAY-FBR-1"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("""
            {"billerTransactionId":"FBR-TX-777","status":"SUCCEEDED"}
            """, MediaType.APPLICATION_JSON));

    BillerPaymentResult result = adapter.queryStatus("PAY-FBR-1");

    assertEquals(BillerPaymentResult.BillerOutcomeStatus.SUCCEEDED, result.status());
    assertEquals("FBR-TX-777", result.billerTransactionId());
    server.verify();
  }

  @Test
  void shouldAutoRegisterFiberNetAdapterInBillerRegistry() {
    new ApplicationContextRunner()
        .withUserConfiguration(BillerConfiguration.class)
        .withPropertyValues(
            "paylink.biller.electroco-base-url=http://localhost:8081",
            "paylink.biller.aquaco-base-url=http://localhost:8082",
            "paylink.biller.topupnet-base-url=http://localhost:8083",
            "paylink.biller.topupnet-callback-url=http://localhost:8080/api/callbacks/topupnet",
            "paylink.biller.fibernet-base-url=http://localhost:8094",
            "paylink.biller.connect-timeout=3s",
            "paylink.biller.read-timeout=10s")
        .run(context -> {
          BillerAdapterRegistry registry = context.getBean(BillerAdapterRegistry.class);
          BillerAdapter registered = registry.getAdapter(BillerCode.FIBERNET);
          assertInstanceOf(FiberNetAdapter.class, registered);
          assertEquals("accountNumber", registered.accountFieldName());
        });
  }
}