package com.paylink.paylink.biller;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

public class ElectroCoAdapter implements BillerAdapter {

  private final RestClient restClient;

  public ElectroCoAdapter(RestClient restClient) {
    this.restClient = restClient;
  }

  @Override
  public BillerCode supportedBiller() {
    return BillerCode.ELECTROCO;
  }

  @Override
  public String accountFieldName() {
    return "meterNumber";
  }

  @Override
  public BillInquiryResult inquire(String subscriberAccount) {
    InquiryResponse response =
        restClient.get().uri("/api/v1/bills/{meter}", subscriberAccount).retrieve().body(InquiryResponse.class);
    boolean due = "DUE".equals(response.status());
    return new BillInquiryResult(
        BillerCode.ELECTROCO, subscriberAccount, response.customerName(), response.amountDue(), due);
  }

  @Override
  public BillerPaymentResult pay(BillerPaymentRequest request) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("paymentReference", request.paymentReference());
    body.put("meterNumber", request.subscriberAccount());
    body.put("amount", request.amount());
    try {
      PaymentResponse response =
          restClient.post().uri("/api/v1/payments").contentType(MediaType.APPLICATION_JSON)
              .body(body).retrieve().body(PaymentResponse.class);
      return BillerPaymentResult.succeeded(response.billerTransactionId());
    } catch (RestClientResponseException e) {
      ErrorResponse error = e.getResponseBodyAs(ErrorResponse.class);
      if (error == null) {
        return BillerPaymentResult.failed("HTTP_" + e.getStatusCode().value(), e.getMessage());
      }
      return BillerPaymentResult.failed(error.errorCode(), error.message());
    } catch (ResourceAccessException e) {
      return BillerPaymentResult.timeout();
    }
  }

  @Override
  public BillerPaymentResult queryStatus(String paymentReference) {
    try {
      PaymentResponse response =
          restClient.get().uri("/api/v1/payments/{ref}", paymentReference).retrieve().body(PaymentResponse.class);
      return BillerPaymentResult.succeeded(response.billerTransactionId());
    } catch (RestClientResponseException e) {
      return BillerPaymentResult.failed("HTTP_" + e.getStatusCode().value(), e.getMessage());
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record InquiryResponse(String customerName, BigDecimal amountDue, String status) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record PaymentResponse(String billerTransactionId, String status) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record ErrorResponse(String errorCode, String message) {}
}
