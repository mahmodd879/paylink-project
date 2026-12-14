package com.paylink.paylink.biller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadGateway;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerTimeoutException;
import com.paylink.paylink.payment.port.BillerUnavailableException;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ElectroCoAdapterTest {

  private static final BillerKey KEY = new BillerKey("ELECTROCO", "ELECTRICITY");
  private static final String INQUIRY_URL = "http://electroco-mock:8081/api/v1/bills/";
  private static final String PAY_URL = "http://electroco-mock:8081/api/v1/payments";

  private MockRestServiceServer server;
  private ElectroCoAdapter adapter;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://electroco-mock:8081");
    server = MockRestServiceServer.bindTo(builder).build();
    adapter = new ElectroCoAdapter(builder.build());
  }

  private BillInquiryCommand inquiry(String meter) {
    return new BillInquiryCommand(KEY, Map.of("meterNumber", meter));
  }

  private BillPaymentCommand payment(String reference) {
    return new BillPaymentCommand("MTR-101", KEY, new BigDecimal("350.00"), reference);
  }

  @Test
  void shouldReturnPayableBillOnInquiry() {
    server.expect(requestTo(INQUIRY_URL + "MTR-101"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("""
            {"meterNumber":"MTR-101","customerName":"Ahmed Hassan","amountDue":350.00,"status":"DUE"}
            """, MediaType.APPLICATION_JSON));

    BillInquiryResult result = adapter.inquire(inquiry("MTR-101"));

    assertEquals("MTR-101", result.providerReference());
    assertEquals(KEY, result.biller());
    assertEquals("Ahmed Hassan", result.customerName());
    assertEquals(new BigDecimal("350.00"), result.billAmount());
    assertTrue(result.payable());
    server.verify();
  }

  @Test
  void shouldReturnNotPayableWhenNoBillDue() {
    server.expect(requestTo(INQUIRY_URL + "0000"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("""
            {"meterNumber":"0000","customerName":"Ahmed Hassan","amountDue":0,"status":"NO_BILL_DUE"}
            """, MediaType.APPLICATION_JSON));

    BillInquiryResult result = adapter.inquire(inquiry("0000"));

    assertFalse(result.payable());
    server.verify();
  }

  @Test
  void inquiryShouldThrowTimeoutWhenBillerDoesNotAnswer() {
    server.expect(requestTo(INQUIRY_URL + "MTR-101"))
        .andRespond(request -> {
          throw new IOException("Read timed out");
        });

    assertThrows(BillerTimeoutException.class, () -> adapter.inquire(inquiry("MTR-101")));
  }

  @Test
  void inquiryShouldThrowUnavailableWhenBillerReturnsError() {
    server.expect(requestTo(INQUIRY_URL + "MTR-101"))
        .andRespond(withBadGateway());

    assertThrows(BillerUnavailableException.class, () -> adapter.inquire(inquiry("MTR-101")));
  }

  @Test
  void shouldReturnSuccessOnSuccessfulPayment() {
    server.expect(requestTo(PAY_URL))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().json("""
            {"paymentReference":"PAY-1","meterNumber":"MTR-101","amount":350.00}
            """))
        .andRespond(withSuccess("""
            {"paymentReference":"PAY-1","billerTransactionId":"ELC-99887766","status":"SUCCESS"}
            """, MediaType.APPLICATION_JSON));

    BillPaymentResult result = adapter.pay(payment("PAY-1"));

    assertEquals(BillPaymentStatus.SUCCESS, result.status());
    assertEquals("ELC-99887766", result.providerReference());
    server.verify();
  }

  @Test
  void shouldReturnRefusedWhenBillerReturnsBadGateway() {
    server.expect(requestTo(PAY_URL))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withBadGateway().contentType(MediaType.APPLICATION_JSON).body("""
            {"status":"FAILED","errorCode":"BILLER_ERROR","message":"ElectroCo payment rejected"}
            """));

    BillPaymentResult result = adapter.pay(payment("PAY-2"));

    assertEquals(BillPaymentStatus.REFUSED, result.status());
    assertEquals("PAY-2", result.providerReference());
    assertTrue(result.message().contains("BILLER_ERROR"));
    server.verify();
  }

  @Test
  void shouldReturnUnknownWhenBillerDoesNotAnswerInTime() {
    server.expect(requestTo(PAY_URL))
        .andExpect(method(HttpMethod.POST))
        .andRespond(request -> {
          throw new IOException("Read timed out");
        });

    BillPaymentResult result = adapter.pay(payment("PAY-T1"));

    assertEquals(BillPaymentStatus.UNKNOWN, result.status());
    assertEquals("PAY-T1", result.providerReference());
    server.verify();
  }
}
