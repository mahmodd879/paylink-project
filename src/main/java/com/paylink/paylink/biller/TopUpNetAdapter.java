package com.paylink.paylink.biller;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.MediaType;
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
  public BillerCode supportedBiller() {
    return BillerCode.TOPUPNET;
  }

  @Override
  public String accountFieldName() {
    return "mobileNumber";
  }

  @Override
  public BillInquiryResult inquire(String subscriberAccount) {
    InquiryResponse response =
        restClient.get()
            .uri("/api/v1/topup/inquiry/{phone}", subscriberAccount)
            .retrieve()
            .body(InquiryResponse.class);
    boolean due = "DUE".equals(response.status());
    return new BillInquiryResult(
        BillerCode.TOPUPNET, subscriberAccount, response.carrier(), response.amountDue(), due);
  }

  @Override
  public BillerPaymentResult pay(BillerPaymentRequest request) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("paymentReference", request.paymentReference());
    body.put("phoneNumber", request.subscriberAccount());
    body.put("amount", request.amount());
    body.put("callbackUrl", callbackUrl);
    try {
      PaymentResponse response =
          restClient.post()
              .uri("/api/v1/topup/pay")
              .contentType(MediaType.APPLICATION_JSON)
              .body(body)
              .retrieve()
              .body(PaymentResponse.class);
      if ("ACCEPTED".equalsIgnoreCase(response.status()) || "PENDING".equalsIgnoreCase(response.status())) {
        return BillerPaymentResult.pending(response.billerTransactionId());
      }
      if ("SUCCESS".equalsIgnoreCase(response.status())) {
        return BillerPaymentResult.succeeded(response.billerTransactionId());
      }
      return BillerPaymentResult.failed(response.errorCode(), response.message());
    } catch (RestClientResponseException e) {
      return BillerPaymentResult.failed("HTTP_" + e.getStatusCode().value(), e.getMessage());
    }
  }

  @Override
  public BillerPaymentResult queryStatus(String paymentReference) {
    try {
      PaymentResponse response =
          restClient.get()
              .uri("/api/v1/topup/status/{ref}", paymentReference)
              .retrieve()
              .body(PaymentResponse.class);
      if ("SUCCESS".equalsIgnoreCase(response.status())) {
        return BillerPaymentResult.succeeded(response.billerTransactionId());
      }
      if ("PENDING".equalsIgnoreCase(response.status()) || "ACCEPTED".equalsIgnoreCase(response.status())) {
        return BillerPaymentResult.pending(response.billerTransactionId());
      }
      return BillerPaymentResult.failed(response.errorCode(), response.message());
    } catch (RestClientResponseException e) {
      return BillerPaymentResult.failed("HTTP_" + e.getStatusCode().value(), e.getMessage());
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record InquiryResponse(String carrier, BigDecimal amountDue, String status) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record PaymentResponse(
      String billerTransactionId, String status, String errorCode, String message) {}
}
