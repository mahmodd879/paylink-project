package com.paylink.paylink.biller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadGateway;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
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

class AquaCoAdapterTest {

  private static final BillerKey KEY = new BillerKey("AQUACO", "WATER");
  private static final String URL = "http://aquaco-mock:8082/soap/water";

  private MockRestServiceServer server;
  private AquaCoAdapter adapter;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://aquaco-mock:8082");
    server = MockRestServiceServer.bindTo(builder).build();
    adapter = new AquaCoAdapter(builder.build());
  }

  private BillInquiryCommand inquiry(String account) {
    return new BillInquiryCommand(KEY, Map.of("accountNumber", account));
  }

  private BillPaymentCommand payment(String reference, String amount) {
    return new BillPaymentCommand("WTR-55", KEY, new BigDecimal(amount), reference);
  }

  @Test
  void shouldParseSoapWaterBillInquiry() {
    server.expect(requestTo(URL))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_XML))
        .andExpect(content().string(containsString("<GetWaterBillRequest>")))
        .andExpect(content().string(containsString("<AccountNo>WTR-55</AccountNo>")))
        .andRespond(withSuccess("""
            <Envelope><Body><GetWaterBillResponse>
                <AccountNo>WTR-55</AccountNo>
                <SubscriberName>Sara Mahmoud</SubscriberName>
                <DueBalance>220.00</DueBalance>
                <BillState>DUE</BillState>
            </GetWaterBillResponse></Body></Envelope>
            """, MediaType.TEXT_XML));

    BillInquiryResult result = adapter.inquire(inquiry("WTR-55"));

    assertEquals("WTR-55", result.providerReference());
    assertEquals(KEY, result.biller());
    assertEquals("Sara Mahmoud", result.customerName());
    assertEquals(new BigDecimal("220.00"), result.billAmount());
    assertTrue(result.payable());
    server.verify();
  }

  @Test
  void inquiryShouldThrowTimeoutWhenBillerDoesNotAnswer() {
    server.expect(requestTo(URL))
        .andRespond(request -> {
          throw new IOException("Read timed out");
        });

    assertThrows(BillerTimeoutException.class, () -> adapter.inquire(inquiry("WTR-55")));
  }

  @Test
  void inquiryShouldThrowUnavailableWhenBillerReturnsError() {
    server.expect(requestTo(URL)).andRespond(withBadGateway());

    assertThrows(BillerUnavailableException.class, () -> adapter.inquire(inquiry("WTR-55")));
  }

  @Test
  void shouldReturnSuccessOnApprovedSoapPayment() {
    server.expect(requestTo(URL))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().string(containsString("<PayWaterBillRequest>")))
        .andExpect(content().string(containsString("<ClientTxRef>PAY-10</ClientTxRef>")))
        .andExpect(content().string(containsString("<AccountNo>WTR-55</AccountNo>")))
        .andExpect(content().string(containsString("<PaidAmount>220.00</PaidAmount>")))
        .andRespond(withSuccess("""
            <Envelope><Body><PayWaterBillResponse>
                <ClientTxRef>PAY-10</ClientTxRef>
                <WaterReceiptId>AQC-11223344</WaterReceiptId>
                <ResultCode>APPROVED</ResultCode>
            </PayWaterBillResponse></Body></Envelope>
            """, MediaType.TEXT_XML));

    BillPaymentResult result = adapter.pay(payment("PAY-10", "220.00"));

    assertEquals(BillPaymentStatus.SUCCESS, result.status());
    assertEquals("AQC-11223344", result.providerReference());
    server.verify();
  }

  @Test
  void shouldReturnRefusedOnSoapFault() {
    server.expect(requestTo(URL))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withBadRequest().contentType(MediaType.TEXT_XML).body("""
            <Envelope><Body><Fault>
                <FaultCode>AQ_OVERPAYMENT</FaultCode>
                <FaultString>Paid amount exceeds due bill</FaultString>
            </Fault></Body></Envelope>
            """));

    BillPaymentResult result = adapter.pay(payment("PAY-11", "500.00"));

    assertEquals(BillPaymentStatus.REFUSED, result.status());
    assertEquals("PAY-11", result.providerReference());
    assertTrue(result.message().contains("AQ_OVERPAYMENT"));
    assertTrue(result.message().contains("Paid amount exceeds due bill"));
    server.verify();
  }

  @Test
  void shouldReturnUnknownWhenBillerDoesNotAnswerInTime() {
    server.expect(requestTo(URL))
        .andExpect(method(HttpMethod.POST))
        .andRespond(request -> {
          throw new IOException("Read timed out");
        });

    BillPaymentResult result = adapter.pay(payment("PAY-T2", "220.00"));

    assertEquals(BillPaymentStatus.UNKNOWN, result.status());
    assertEquals("PAY-T2", result.providerReference());
    server.verify();
  }
}
