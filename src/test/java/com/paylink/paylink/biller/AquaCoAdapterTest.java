package com.paylink.paylink.biller;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class AquaCoAdapterTest {

  private MockRestServiceServer server;
  private AquaCoAdapter adapter;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://aquaco-mock:8082");
    server = MockRestServiceServer.bindTo(builder).build();
    adapter = new AquaCoAdapter(builder.build());
  }

  @Test
  void shouldParseSoapWaterBillInquiry() {
    server.expect(requestTo("http://aquaco-mock:8082/soap/water"))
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

    BillInquiryResult result = adapter.inquire("WTR-55");

    assertEquals(BillerCode.AQUACO, result.billerCode());
    assertEquals("Sara Mahmoud", result.subscriberName());
    assertEquals(new BigDecimal("220.00"), result.amountDue());
    assertTrue(result.due());
    server.verify();
  }

  @Test
  void shouldReturnSucceededOnApprovedSoapPayment() {
    server.expect(requestTo("http://aquaco-mock:8082/soap/water"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().string(containsString("<PayWaterBillRequest>")))
        .andExpect(content().string(containsString("<ClientTxRef>PAY-10</ClientTxRef>")))
        .andExpect(content().string(containsString("<PaidAmount>220.00</PaidAmount>")))
        .andRespond(withSuccess("""
            <Envelope><Body><PayWaterBillResponse>
                <ClientTxRef>PAY-10</ClientTxRef>
                <WaterReceiptId>AQC-11223344</WaterReceiptId>
                <ResultCode>APPROVED</ResultCode>
            </PayWaterBillResponse></Body></Envelope>
            """, MediaType.TEXT_XML));

    BillerPaymentResult result =
        adapter.pay(new BillerPaymentRequest("PAY-10", "WTR-55", new BigDecimal("220.00")));

    assertEquals(BillerPaymentResult.BillerOutcomeStatus.SUCCEEDED, result.status());
    assertEquals("AQC-11223344", result.billerTransactionId());
    server.verify();
  }

  @Test
  void shouldParseSoapFaultAsFailedPayment() {
    server.expect(requestTo("http://aquaco-mock:8082/soap/water"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withBadRequest().contentType(MediaType.TEXT_XML).body("""
            <Envelope><Body><Fault>
                <FaultCode>AQ_OVERPAYMENT</FaultCode>
                <FaultString>Paid amount exceeds due bill</FaultString>
            </Fault></Body></Envelope>
            """));

    BillerPaymentResult result =
        adapter.pay(new BillerPaymentRequest("PAY-11", "WTR-55", new BigDecimal("500.00")));

    assertEquals(BillerPaymentResult.BillerOutcomeStatus.FAILED, result.status());
    assertEquals("AQ_OVERPAYMENT", result.errorCode());
    assertEquals("Paid amount exceeds due bill", result.errorMessage());
    server.verify();
  }
}
