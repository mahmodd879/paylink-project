package com.paylink.paylink.biller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadGateway;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ElectroCoAdapterTest {

  private MockRestServiceServer server;
  private ElectroCoAdapter adapter;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://electroco-mock:8081");
    server = MockRestServiceServer.bindTo(builder).build();
    adapter = new ElectroCoAdapter(builder.build());
  }

  @Test
  void shouldReturnDueBillOnInquiry() {
    server.expect(requestTo("http://electroco-mock:8081/api/v1/bills/MTR-101"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("""
            {"meterNumber":"MTR-101","customerName":"Ahmed Hassan","amountDue":350.00,"status":"DUE"}
            """, MediaType.APPLICATION_JSON));

    BillInquiryResult result = adapter.inquire("MTR-101");

    assertEquals(BillerCode.ELECTROCO, result.billerCode());
    assertEquals("MTR-101", result.subscriberAccount());
    assertEquals("Ahmed Hassan", result.subscriberName());
    assertEquals(new BigDecimal("350.00"), result.amountDue());
    assertTrue(result.due());
    server.verify();
  }

  @Test
  void shouldReturnNoBillDueWhenZero() {
    server.expect(requestTo("http://electroco-mock:8081/api/v1/bills/0000"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("""
            {"meterNumber":"0000","customerName":"Ahmed Hassan","amountDue":0,"status":"NO_BILL_DUE"}
            """, MediaType.APPLICATION_JSON));

    BillInquiryResult result = adapter.inquire("0000");

    assertFalse(result.due());
    assertEquals(BigDecimal.ZERO, result.amountDue());
    server.verify();
  }

  @Test
  void shouldReturnSucceededOnSuccessfulPayment() {
    server.expect(requestTo("http://electroco-mock:8081/api/v1/payments"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().json("""
            {"paymentReference":"PAY-1","meterNumber":"MTR-101","amount":350.00}
            """))
        .andRespond(withSuccess("""
            {"paymentReference":"PAY-1","billerTransactionId":"ELC-99887766","status":"SUCCESS"}
            """, MediaType.APPLICATION_JSON));

    BillerPaymentResult result =
        adapter.pay(new BillerPaymentRequest("PAY-1", "MTR-101", new BigDecimal("350.00")));

    assertEquals(BillerPaymentResult.BillerOutcomeStatus.SUCCEEDED, result.status());
    assertEquals("ELC-99887766", result.billerTransactionId());
    assertNull(result.errorCode());
    server.verify();
  }

  @Test
  void shouldReturnFailedWhenBillerReturnsBadGateway() {
    server.expect(requestTo("http://electroco-mock:8081/api/v1/payments"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withBadGateway().contentType(MediaType.APPLICATION_JSON).body("""
            {"status":"FAILED","errorCode":"BILLER_ERROR","message":"ElectroCo payment rejected"}
            """));

    BillerPaymentResult result =
        adapter.pay(new BillerPaymentRequest("PAY-2", "MTR-101", new BigDecimal("350.00")));

    assertEquals(BillerPaymentResult.BillerOutcomeStatus.FAILED, result.status());
    assertEquals("BILLER_ERROR", result.errorCode());
    server.verify();
  }
}
