package com.paylink.paylink.biller;

import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillerTimeoutException;
import com.paylink.paylink.payment.port.BillerUnavailableException;
import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

public class AquaCoAdapter implements BillerAdapter {

  private final RestClient restClient;

  public AquaCoAdapter(RestClient restClient) {
    this.restClient = restClient;
  }

  @Override
  public String billerCode() {
    return "AQUACO";
  }

  @Override
  public BillInquiryResult inquire(BillInquiryCommand command) {
    String account = command.inputFields().get("accountNumber");
    String xml = "<Envelope><Body><GetWaterBillRequest><AccountNo>" + account
        + "</AccountNo></GetWaterBillRequest></Body></Envelope>";
    try {
      String response = post(xml);
      return new BillInquiryResult(
          account, command.biller(), new BigDecimal(tag(response, "DueBalance")),
          tag(response, "SubscriberName"), null);
    } catch (ResourceAccessException e) {
      throw new BillerTimeoutException("AquaCo did not answer the inquiry in time");
    } catch (RestClientResponseException e) {
      throw new BillerUnavailableException("AquaCo inquiry failed: HTTP " + e.getStatusCode().value());
    }
  }

  @Override
  public BillPaymentResult pay(BillPaymentCommand command) {
    String xml = "<Envelope><Body><PayWaterBillRequest><ClientTxRef>" + command.paymentReference()
        + "</ClientTxRef><AccountNo>" + command.providerReference()
        + "</AccountNo><PaidAmount>" + command.amount().toPlainString()
        + "</PaidAmount></PayWaterBillRequest></Body></Envelope>";
    try {
      String response = post(xml);
      return new BillPaymentResult(tag(response, "WaterReceiptId"), BillPaymentStatus.SUCCESS, null);
    } catch (ResourceAccessException e) {
      return new BillPaymentResult(command.paymentReference(), BillPaymentStatus.UNKNOWN, "AquaCo timeout");
    } catch (RestClientResponseException e) {
      return new BillPaymentResult(command.paymentReference(), BillPaymentStatus.REFUSED, faultMessage(e));
    }
  }

  @Override
  public BillPaymentResult queryStatus(String paymentReference) {
    String xml = "<Envelope><Body><QueryWaterTxRequest><ClientTxRef>" + paymentReference
        + "</ClientTxRef></QueryWaterTxRequest></Body></Envelope>";
    try {
      String response = post(xml);
      return new BillPaymentResult(tag(response, "WaterReceiptId"), BillPaymentStatus.SUCCESS, null);
    } catch (ResourceAccessException e) {
      return new BillPaymentResult(paymentReference, BillPaymentStatus.UNKNOWN, "AquaCo timeout");
    } catch (RestClientResponseException e) {
      return new BillPaymentResult(paymentReference, BillPaymentStatus.UNKNOWN, faultMessage(e));
    }
  }

  private String post(String xml) {
    return restClient.post().uri("/soap/water").contentType(MediaType.TEXT_XML)
        .body(xml).retrieve().body(String.class);
  }

  private String faultMessage(RestClientResponseException e) {
    String body = e.getResponseBodyAsString();
    String code = tag(body, "FaultCode");
    if (code.isEmpty()) {
      return "HTTP " + e.getStatusCode().value();
    }
    return code + ": " + tag(body, "FaultString");
  }

  private static String tag(String xml, String name) {
    Matcher m = Pattern.compile("<" + name + ">(.*?)</" + name + ">", Pattern.DOTALL).matcher(xml);
    return m.find() ? m.group(1).trim() : "";
  }
}
