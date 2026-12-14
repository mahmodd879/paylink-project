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

public class ElectroCoAdapter implements BillerAdapter {

  private final RestClient restClient;

  public ElectroCoAdapter(RestClient restClient) {
    this.restClient = restClient;
  }

  @Override
  public String billerCode() {
    return "ELECTROCO";
  }

  @Override
  public BillInquiryResult inquire(BillInquiryCommand command) {
    String meter = command.inputFields().get("meterNumber");
    try {
      InquiryResponse response = restClient.get().uri("/api/v1/bills/{meter}", meter)
          .retrieve().body(InquiryResponse.class);
      return new BillInquiryResult(
          meter, command.biller(), response.amountDue(), response.customerName(), null);
    } catch (ResourceAccessException e) {
      throw new BillerTimeoutException("ElectroCo did not answer the inquiry in time");
    } catch (RestClientResponseException e) {
      throw new BillerUnavailableException("ElectroCo inquiry failed: HTTP " + e.getStatusCode().value());
    }
  }

  @Override
  public BillPaymentResult pay(BillPaymentCommand command) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("paymentReference", command.paymentReference());
    body.put("meterNumber", command.providerReference());
    body.put("amount", command.amount());
    try {
      PaymentResponse response = restClient.post().uri("/api/v1/payments")
          .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(PaymentResponse.class);
      return new BillPaymentResult(response.billerTransactionId(), BillPaymentStatus.SUCCESS, null);
    } catch (ResourceAccessException e) {
      return new BillPaymentResult(command.paymentReference(), BillPaymentStatus.UNKNOWN, "ElectroCo timeout");
    } catch (RestClientResponseException e) {
      ErrorResponse error = e.getResponseBodyAs(ErrorResponse.class);
      String message = error == null ? "HTTP " + e.getStatusCode().value() : error.errorCode() + ": " + error.message();
      return new BillPaymentResult(command.paymentReference(), BillPaymentStatus.REFUSED, message);
    }
  }

  @Override
  public BillPaymentResult queryStatus(String paymentReference) {
    try {
      PaymentResponse response = restClient.get().uri("/api/v1/payments/{ref}", paymentReference)
          .retrieve().body(PaymentResponse.class);
      return new BillPaymentResult(response.billerTransactionId(), BillPaymentStatus.SUCCESS, null);
    } catch (ResourceAccessException e) {
      return new BillPaymentResult(paymentReference, BillPaymentStatus.UNKNOWN, "ElectroCo timeout");
    } catch (RestClientResponseException e) {
      return new BillPaymentResult(paymentReference, BillPaymentStatus.UNKNOWN, "HTTP " + e.getStatusCode().value());
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record InquiryResponse(String customerName, BigDecimal amountDue, String status) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record PaymentResponse(String billerTransactionId, String status) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record ErrorResponse(String errorCode, String message) {}
}
