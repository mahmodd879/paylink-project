package com.paylink.paylink.biller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withAccepted;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class TopUpNetAdapterTest {

  private MockRestServiceServer server;
  private TopUpNetAdapter adapter;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://topupnet-mock:8083");
    server = MockRestServiceServer.bindTo(builder).build();
    adapter = new TopUpNetAdapter(builder.build(), "http://app:8080/api/callbacks/topupnet");
  }

  @Test
  void shouldInquirePhoneTopUpBill() {
    server.expect(requestTo("http://topupnet-mock:8083/api/v1/topup/inquiry/01001234567"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("""
            {"phoneNumber":"01001234567","carrier":"PayLink Mobile","amountDue":100.00,"status":"DUE"}
            """, MediaType.APPLICATION_JSON));

    BillInquiryResult result = adapter.inquire("01001234567");

    assertEquals(BillerCode.TOPUPNET, result.billerCode());
    assertEquals("PayLink Mobile", result.subscriberName());
    assertEquals(new BigDecimal("100.00"), result.amountDue());
    assertTrue(result.due());
    server.verify();
  }

  @Test
  void shouldReturnPendingWhenTopUpNetAcceptsAsyncPayment() {
    server.expect(requestTo("http://topupnet-mock:8083/api/v1/topup/pay"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().json("""
            {
              "paymentReference": "PAY-99",
              "phoneNumber": "01001234567",
              "amount": 100.00,
              "callbackUrl": "http://app:8080/api/callbacks/topupnet"
            }
            """))
        .andRespond(withAccepted().contentType(MediaType.APPLICATION_JSON).body("""
            {"paymentReference":"PAY-99","billerTransactionId":"TOP-55667788","status":"ACCEPTED"}
            """));

    BillerPaymentResult result =
        adapter.pay(new BillerPaymentRequest("PAY-99", "01001234567", new BigDecimal("100.00")));

    assertEquals(BillerPaymentResult.BillerOutcomeStatus.PENDING, result.status());
    assertEquals("TOP-55667788", result.billerTransactionId());
    server.verify();
  }
}
