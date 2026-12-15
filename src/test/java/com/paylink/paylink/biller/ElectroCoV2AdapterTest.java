package com.paylink.paylink.biller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadGateway;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ElectroCoV2AdapterTest {

  private static final String SECRET = "test-v2-secret";

  private MockRestServiceServer server;
  private ElectroCoV2Adapter adapter;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder =
        RestClient.builder().baseUrl("http://electroco-mock:8081");
    server = MockRestServiceServer.bindTo(builder).build();
    adapter = new ElectroCoV2Adapter(builder.build(), SECRET);
  }

  @Test
  void shouldInquireAndSignGetRequest() throws Exception {
    String path = "/api/v2/accounts/MTR-101/bill";
    server.expect(requestTo("http://electroco-mock:8081" + path))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header("X-Signature", sign("GET:" + path)))
        .andRespond(withSuccess("""
            {"accountId":"MTR-101","subscriberFullName":"Ahmed Hassan",
            "balanceDuePiasters":35000,"billState":"UNPAID"}
            """, MediaType.APPLICATION_JSON));

    BillInquiryResult result = adapter.inquire("MTR-101");

    assertEquals(new BigDecimal("350.00"), result.amountDue());
    assertEquals("Ahmed Hassan", result.subscriberName());
    assertTrue(result.due());
    server.verify();
  }

  @Test
  void shouldReturnSettledInquiry() throws Exception {
    String path = "/api/v2/accounts/0000/bill";
    server.expect(requestTo("http://electroco-mock:8081" + path))
        .andExpect(header("X-Signature", sign("GET:" + path)))
        .andRespond(withSuccess("""
            {"accountId":"0000","subscriberFullName":"Ahmed Hassan",
            "balanceDuePiasters":0,"billState":"SETTLED"}
            """, MediaType.APPLICATION_JSON));

    BillInquiryResult result = adapter.inquire("0000");

    assertFalse(result.due());
    assertEquals(BigDecimal.ZERO.setScale(2), result.amountDue());
    server.verify();
  }

  @Test
  void shouldPayWithPiastersAndSignature() throws Exception {
    String path = "/api/v2/transactions";
    String rawBody =
        "{\"clientRef\":\"PAY-1\",\"accountId\":\"MTR-101\",\"amountPiasters\":35000}";
    server.expect(requestTo("http://electroco-mock:8081" + path))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header(
            "X-Signature", sign("POST:" + path + ":" + rawBody)))
        .andRespond(withSuccess("""
            {"clientRef":"PAY-1","providerTxId":"ELC2-99887766",
            "txState":"COMPLETED"}
            """, MediaType.APPLICATION_JSON));

    BillerPaymentResult result = adapter.pay(
        new BillerPaymentRequest(
            "PAY-1", "MTR-101", new BigDecimal("350.00")));

    assertEquals(
        BillerPaymentResult.BillerOutcomeStatus.SUCCEEDED, result.status());
    assertEquals("ELC2-99887766", result.billerTransactionId());
    assertNull(result.errorCode());
    server.verify();
  }

  @Test
  void shouldMapRejectedPaymentToFailed() {
    String path = "/api/v2/transactions";
    server.expect(requestTo("http://electroco-mock:8081" + path))
        .andRespond(withBadGateway()
            .contentType(MediaType.APPLICATION_JSON)
            .body("""
                {"txState":"REJECTED","code":"INSUFFICIENT_FUNDS",
                "detail":"Amount rejected"}
                """));

    BillerPaymentResult result = adapter.pay(
        new BillerPaymentRequest(
            "PAY-2", "MTR-101", new BigDecimal("350.00")));

    assertEquals(BillerPaymentResult.BillerOutcomeStatus.FAILED, result.status());
    assertEquals("INSUFFICIENT_FUNDS", result.errorCode());
    assertEquals("Amount rejected", result.errorMessage());
    server.verify();
  }

  @Test
  void shouldMapPendingPayment() {
    String path = "/api/v2/transactions";
    server.expect(requestTo("http://electroco-mock:8081" + path))
        .andRespond(withSuccess("""
            {"clientRef":"PAY-3","providerTxId":"ELC2-PENDING",
            "txState":"PENDING"}
            """, MediaType.APPLICATION_JSON));

    BillerPaymentResult result = adapter.pay(
        new BillerPaymentRequest(
            "PAY-3", "MTR-101", new BigDecimal("350.00")));

    assertEquals(BillerPaymentResult.BillerOutcomeStatus.PENDING, result.status());
    assertEquals("ELC2-PENDING", result.billerTransactionId());
    server.verify();
  }

  @Test
  void shouldMapResourceAccessToTimeout() {
    String path = "/api/v2/transactions";
    server.expect(requestTo("http://electroco-mock:8081" + path))
        .andRespond(request -> {
          throw new IOException("Read timed out");
        });

    BillerPaymentResult result = adapter.pay(
        new BillerPaymentRequest(
            "PAY-T1", "MTR-101", new BigDecimal("350.00")));

    assertEquals(BillerPaymentResult.BillerOutcomeStatus.TIMEOUT, result.status());
    server.verify();
  }

  @Test
  void shouldQueryStatusAndSignGetRequest() throws Exception {
    String path = "/api/v2/transactions/PAY-4";
    server.expect(requestTo("http://electroco-mock:8081" + path))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header("X-Signature", sign("GET:" + path)))
        .andRespond(withSuccess("""
            {"clientRef":"PAY-4","providerTxId":"ELC2-STATUS",
            "txState":"COMPLETED"}
            """, MediaType.APPLICATION_JSON));

    BillerPaymentResult result = adapter.queryStatus("PAY-4");

    assertEquals(
        BillerPaymentResult.BillerOutcomeStatus.SUCCEEDED, result.status());
    assertEquals("ELC2-STATUS", result.billerTransactionId());
    server.verify();
  }

  @Test
  void shouldMapQueryStatusErrorAndTimeout() {
    String failedPath = "/api/v2/transactions/PAY-FAIL";
    server.expect(requestTo("http://electroco-mock:8081" + failedPath))
        .andRespond(withBadGateway()
            .contentType(MediaType.APPLICATION_JSON)
            .body("""
                {"txState":"REJECTED","code":"PROVIDER_DOWN",
                "detail":"Unavailable"}
                """));

    BillerPaymentResult failed = adapter.queryStatus("PAY-FAIL");

    assertEquals(BillerPaymentResult.BillerOutcomeStatus.FAILED, failed.status());
    assertEquals("PROVIDER_DOWN", failed.errorCode());
    server.verify();
    server.reset();

    String timeoutPath = "/api/v2/transactions/PAY-TIMEOUT";
    server.expect(requestTo("http://electroco-mock:8081" + timeoutPath))
        .andRespond(request -> {
          throw new IOException("Read timed out");
        });

    BillerPaymentResult timeout = adapter.queryStatus("PAY-TIMEOUT");
    assertEquals(
        BillerPaymentResult.BillerOutcomeStatus.TIMEOUT, timeout.status());
    server.verify();
  }

  private static String sign(String canonicalPayload) throws Exception {
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(
        SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
    byte[] digest =
        mac.doFinal(canonicalPayload.getBytes(StandardCharsets.UTF_8));
    StringBuilder hex = new StringBuilder(digest.length * 2);
    for (byte value : digest) {
      hex.append(String.format("%02x", value));
    }
    return hex.toString();
  }
}
