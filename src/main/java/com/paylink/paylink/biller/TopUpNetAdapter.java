package com.paylink.paylink.biller;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillerTimeoutException;
import com.paylink.paylink.payment.port.BillerUnavailableException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

public class TopUpNetAdapter implements BillerAdapter {

  private final RestClient restClient;
  private final String callbackUrl;

  public TopUpNetAdapter(RestClient restClient, String callbackUrl) {
    this.restClient = restClient;
    this.callbackUrl = callbackUrl;
  }

  @Override
  public String billerCode() {
    return "TOPUPNET";
  }

  @Override
  public BillInquiryResult inquire(BillInquiryCommand command) {
    String phone = command.inputFields().get("phoneNumber");
    try {
      InquiryResponse response = restClient.get().uri("/api/v1/topup/inquiry/{phone}", phone)
          .retrieve().body(InquiryResponse.class);
      return new BillInquiryResult(phone, command.biller(), response.amountDue(), response.carrier(), null);
    } catch (ResourceAccessException e) {
      throw new BillerTimeoutException("TopUpNet did not answer the inquiry in time");
    } catch (RestClientResponseException e) {
      throw new BillerUnavailableException("TopUpNet inquiry failed: HTTP " + e.getStatusCode().value());
    }
  }

  @Override
  public BillPaymentResult pay(BillPaymentCommand command) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("paymentReference", command.paymentReference());
    body.put("phoneNumber", command.providerReference());
    body.put("amount", command.amount());
    body.put("callbackUrl", callbackUrl);
    try {
      PaymentResponse response = restClient.post().uri("/api/v1/topup/pay")
          .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(PaymentResponse.class);
      return new BillPaymentResult(response.billerTransactionId(), BillPaymentStatus.UNKNOWN,
          "Accepted, waiting for callback");
    } catch (ResourceAccessException e) {
      return new BillPaymentResult(command.paymentReference(), BillPaymentStatus.UNKNOWN, "TopUpNet timeout");
    } catch (RestClientResponseException e) {
      return new BillPaymentResult(command.paymentReference(), BillPaymentStatus.REFUSED,
          "HTTP " + e.getStatusCode().value());
    }
  }

  @Override
  public BillPaymentResult queryStatus(String paymentReference) {
    try {
      PaymentResponse response = restClient.get().uri("/api/v1/topup/status/{ref}", paymentReference)
          .retrieve().body(PaymentResponse.class);
      BillPaymentStatus status = switch (String.valueOf(response.status())) {
        case "SUCCESS" -> BillPaymentStatus.SUCCESS;
        case "FAILED" -> BillPaymentStatus.REFUSED;
        default -> BillPaymentStatus.UNKNOWN;
      };
      return new BillPaymentResult(response.billerTransactionId(), status, response.message());
    } catch (ResourceAccessException e) {
      return new BillPaymentResult(paymentReference, BillPaymentStatus.UNKNOWN, "TopUpNet timeout");
    } catch (RestClientResponseException e) {
      return new BillPaymentResult(paymentReference, BillPaymentStatus.UNKNOWN, "HTTP " + e.getStatusCode().value());
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record InquiryResponse(String carrier, BigDecimal amountDue, String status) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record PaymentResponse(String billerTransactionId, String status, String message) {}
}
