package com.paylink.paylink.biller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withAccepted;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerTimeoutException;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class TopUpNetAdapterTest {

  private static final BillerKey KEY = new BillerKey("TOPUPNET", "MOBILE_TOPUP");
  private static final String CALLBACK = "http://app:8080/api/callbacks/topupnet";
  private static final String INQUIRY_URL = "http://topupnet-mock:8083/api/v1/topup/inquiry/";
  private static final String PAY_URL = "http://topupnet-mock:8083/api/v1/topup/pay";

  private MockRestServiceServer server;
  private TopUpNetAdapter adapter;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://topupnet-mock:8083");
    server = MockRestServiceServer.bindTo(builder).build();
    adapter = new TopUpNetAdapter(builder.build(), CALLBACK);
  }

  private BillInquiryCommand inquiry(String phone) {
    return new BillInquiryCommand(KEY, Map.of("phoneNumber", phone));
  }

  private BillPaymentCommand payment(String reference) {
    return new BillPaymentCommand("01001234567", KEY, new BigDecimal("100.00"), reference);
  }

  @Test
  void shouldInquirePhoneTopUpBill() {
    server.expect(requestTo(INQUIRY_URL + "01001234567"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("""
            {"phoneNumber":"01001234567","carrier":"PayLink Mobile","amountDue":100.00,"status":"DUE"}
            """, MediaType.APPLICATION_JSON));

    BillInquiryResult result = adapter.inquire(inquiry("01001234567"));

    assertEquals("01001234567", result.providerReference());
    assertEquals(KEY, result.biller());
    assertEquals("PayLink Mobile", result.customerName());
    assertEquals(new BigDecimal("100.00"), result.billAmount());
    assertTrue(result.payable());
    server.verify();
  }

  @Test
  void inquiryShouldThrowTimeoutWhenBillerDoesNotAnswer() {
    server.expect(requestTo(INQUIRY_URL + "01001234567"))
        .andRespond(request -> {
          throw new IOException("Read timed out");
        });

    assertThrows(BillerTimeoutException.class, () -> adapter.inquire(inquiry("01001234567")));
  }

  @Test
  void shouldReturnUnknownWhenTopUpNetAcceptsAsyncPayment() {
    server.expect(requestTo(PAY_URL))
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

    BillPaymentResult result = adapter.pay(payment("PAY-99"));

    assertEquals(BillPaymentStatus.UNKNOWN, result.status());
    assertEquals("TOP-55667788", result.providerReference());
    server.verify();
  }

  @Test
  void shouldReturnUnknownWhenBillerDoesNotAnswerInTime() {
    server.expect(requestTo(PAY_URL))
        .andExpect(method(HttpMethod.POST))
        .andRespond(request -> {
          throw new IOException("Read timed out");
        });

    BillPaymentResult result = adapter.pay(payment("PAY-T3"));

    assertEquals(BillPaymentStatus.UNKNOWN, result.status());
    assertEquals("PAY-T3", result.providerReference());
    server.verify();
  }
}
