package com.paylink.paylink.biller;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

public class FiberNetAdapter implements BillerAdapter {

  private final RestClient restClient;

  public FiberNetAdapter(RestClient restClient) {
    this.restClient = restClient;
  }

  @Override
  public BillerCode supportedBiller() {
    return BillerCode.FIBERNET;
  }

  @Override
  public String accountFieldName() {
    return "accountNumber";
  }

  @Override
  public BillInquiryResult inquire(String subscriberAccount) {
    InquiryResponse response =
        restClient
            .get()
            .uri("/api/v1/subscribers/{account}/bill", subscriberAccount)
            .retrieve()
            .body(InquiryResponse.class);
    boolean due = response != null && response.due();
    BigDecimal amount = (response != null && response.amountDue() != null)
        ? response.amountDue()
        : BigDecimal.ZERO;
    String name = response != null ? response.subscriberName() : null;
    return new BillInquiryResult(BillerCode.FIBERNET, subscriberAccount, name, amount, due);
  }

  @Override
  public BillerPaymentResult pay(BillerPaymentRequest request) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("paymentReference", request.paymentReference());
    body.put("accountNumber", request.subscriberAccount());
    body.put("amount", request.amount());
    try {
      PaymentResponse response =
          restClient
              .post()
              .uri("/api/v1/payments")
              .contentType(MediaType.APPLICATION_JSON)
              .body(body)
              .retrieve()
              .body(PaymentResponse.class);
      if (response == null) {
        return BillerPaymentResult.failed("EMPTY_RESPONSE", "FiberNet returned an empty response");
      }
      if ("PENDING".equalsIgnoreCase(response.status())) {
        return BillerPaymentResult.pending(response.billerTransactionId());
      }
      if ("FAILED".equalsIgnoreCase(response.status())) {
        return BillerPaymentResult.failed("FIBERNET_FAILED", "FiberNet payment rejected");
      }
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
          restClient
              .get()
              .uri("/api/v1/payments/{ref}", paymentReference)
              .retrieve()
              .body(PaymentResponse.class);
      if (response == null || "PENDING".equalsIgnoreCase(response.status())) {
        return BillerPaymentResult.pending(response != null ? response.billerTransactionId() : null);
      }
      if ("FAILED".equalsIgnoreCase(response.status())) {
        return BillerPaymentResult.failed("FIBERNET_FAILED", "FiberNet payment failed");
      }
      return BillerPaymentResult.succeeded(response.billerTransactionId());
    } catch (RestClientResponseException e) {
      return BillerPaymentResult.failed("HTTP_" + e.getStatusCode().value(), e.getMessage());
    } catch (ResourceAccessException e) {
      return BillerPaymentResult.timeout();
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record InquiryResponse(String subscriberName, BigDecimal amountDue, boolean due) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record PaymentResponse(String billerTransactionId, String status) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record ErrorResponse(String errorCode, String message) {}
}