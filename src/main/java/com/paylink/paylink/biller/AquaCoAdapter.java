package com.paylink.paylink.biller;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

public class AquaCoAdapter implements BillerAdapter {

  private final RestClient restClient;

  public AquaCoAdapter(RestClient restClient) {
    this.restClient = restClient;
  }

  @Override
  public BillerCode supportedBiller() {
    return BillerCode.AQUACO;
  }

  @Override
  public String accountFieldName() {
    return "customerNumber";
  }

  @Override
  public BillInquiryResult inquire(String subscriberAccount) {
    String xml = "<Envelope><Body><GetWaterBillRequest><AccountNo>" + subscriberAccount
        + "</AccountNo></GetWaterBillRequest></Body></Envelope>";
    String response = post(xml);
    BigDecimal due = new BigDecimal(tag(response, "DueBalance"));
    return new BillInquiryResult(
        BillerCode.AQUACO,
        subscriberAccount,
        tag(response, "SubscriberName"),
        due,
        "DUE".equals(tag(response, "BillState")));
  }

  @Override
  public BillerPaymentResult pay(BillerPaymentRequest request) {
    String xml = "<Envelope><Body><PayWaterBillRequest><ClientTxRef>" + request.paymentReference()
        + "</ClientTxRef><AccountNo>" + request.subscriberAccount()
        + "</AccountNo><PaidAmount>" + request.amount().toPlainString()
        + "</PaidAmount></PayWaterBillRequest></Body></Envelope>";
    try {
      String response = post(xml);
      return BillerPaymentResult.succeeded(tag(response, "WaterReceiptId"));
    } catch (RestClientResponseException e) {
      return fault(e);
    }
  }

  @Override
  public BillerPaymentResult queryStatus(String paymentReference) {
    String xml = "<Envelope><Body><QueryWaterTxRequest><ClientTxRef>" + paymentReference
        + "</ClientTxRef></QueryWaterTxRequest></Body></Envelope>";
    try {
      String response = post(xml);
      return BillerPaymentResult.succeeded(tag(response, "WaterReceiptId"));
    } catch (RestClientResponseException e) {
      return fault(e);
    }
  }

  private String post(String xml) {
    return restClient.post().uri("/soap/water").contentType(MediaType.TEXT_XML)
        .body(xml).retrieve().body(String.class);
  }

  private BillerPaymentResult fault(RestClientResponseException e) {
    String body = e.getResponseBodyAsString();
    String code = tag(body, "FaultCode");
    String message = tag(body, "FaultString");
    if (code.isEmpty()) {
      return BillerPaymentResult.failed("HTTP_" + e.getStatusCode().value(), e.getMessage());
    }
    return BillerPaymentResult.failed(code, message);
  }

  private static String tag(String xml, String name) {
    Matcher m = Pattern.compile("<" + name + ">(.*?)</" + name + ">", Pattern.DOTALL).matcher(xml);
    return m.find() ? m.group(1).trim() : "";
  }
}
