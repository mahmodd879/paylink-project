package com.paylink.paylink.biller;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

public class ElectroCoV2Adapter implements BillerAdapter {

  private final RestClient restClient;
  private final String secret;
  private final ObjectMapper objectMapper;

  public ElectroCoV2Adapter(RestClient restClient, String secret) {
    this.restClient = restClient;
    this.secret = secret == null ? "" : secret;
    this.objectMapper = new ObjectMapper();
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
    String path = "/api/v2/accounts/" + subscriberAccount + "/bill";
    InquiryResponse response = restClient.get()
        .uri(path)
        .header("X-Signature", sign("GET:" + path))
        .retrieve()
        .body(InquiryResponse.class);
    BigDecimal amountDue =
        BigDecimal.valueOf(response.balanceDuePiasters(), 2);
    boolean due = "UNPAID".equalsIgnoreCase(response.billState());
    return new BillInquiryResult(
        BillerCode.ELECTROCO,
        subscriberAccount,
        response.subscriberFullName(),
        amountDue,
        due);
  }

  @Override
  public BillerPaymentResult pay(BillerPaymentRequest request) {
    String path = "/api/v2/transactions";
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("clientRef", request.paymentReference());
    body.put("accountId", request.subscriberAccount());
    body.put("amountPiasters",
        request.amount().setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact());

    try {
      String rawBody = objectMapper.writeValueAsString(body);
      PaymentResponse response = restClient.post()
          .uri(path)
          .contentType(MediaType.APPLICATION_JSON)
          .header("X-Signature", sign("POST:" + path + ":" + rawBody))
          .body(rawBody)
          .retrieve()
          .body(PaymentResponse.class);
      return mapPaymentOutcome(
          response.providerTxId(),
          response.txState(),
          response.code(),
          response.detail());
    } catch (RestClientResponseException e) {
      ErrorResponse error = e.getResponseBodyAs(ErrorResponse.class);
      if (error == null) {
        return BillerPaymentResult.failed(
            "HTTP_" + e.getStatusCode().value(),
            e.getMessage());
      }
      return BillerPaymentResult.failed(error.code(), error.detail());
    } catch (ResourceAccessException e) {
      return BillerPaymentResult.timeout();
    } catch (JsonProcessingException e) {
      return BillerPaymentResult.failed("INVALID_REQUEST", e.getMessage());
    }
  }

  @Override
  public BillerPaymentResult queryStatus(String paymentReference) {
    String path = "/api/v2/transactions/" + paymentReference;
    try {
      PaymentResponse response = restClient.get()
          .uri(path)
          .header("X-Signature", sign("GET:" + path))
          .retrieve()
          .body(PaymentResponse.class);
      return mapPaymentOutcome(
          response.providerTxId(),
          response.txState(),
          response.code(),
          response.detail());
    } catch (RestClientResponseException e) {
      ErrorResponse error = e.getResponseBodyAs(ErrorResponse.class);
      if (error == null) {
        return BillerPaymentResult.failed(
            "HTTP_" + e.getStatusCode().value(),
            e.getMessage());
      }
      return BillerPaymentResult.failed(error.code(), error.detail());
    } catch (ResourceAccessException e) {
      return BillerPaymentResult.timeout();
    }
  }

  private BillerPaymentResult mapPaymentOutcome(
      String providerTxId,
      String txState,
      String code,
      String detail) {
    if ("COMPLETED".equalsIgnoreCase(txState)) {
      return BillerPaymentResult.succeeded(providerTxId);
    }
    if ("PENDING".equalsIgnoreCase(txState)) {
      return BillerPaymentResult.pending(providerTxId);
    }
    if ("FAILED".equalsIgnoreCase(txState)
        || "REJECTED".equalsIgnoreCase(txState)) {
      return BillerPaymentResult.failed(
          code == null ? "TRANSACTION_" + txState : code,
          detail);
    }
    return BillerPaymentResult.failed("UNKNOWN_TX_STATE", txState);
  }

  private String sign(String canonicalPayload) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      SecretKeySpec key =
          new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),
              "HmacSHA256");
      mac.init(key);
      byte[] digest =
          mac.doFinal(canonicalPayload.getBytes(StandardCharsets.UTF_8));
      StringBuilder hex = new StringBuilder(digest.length * 2);
      for (byte value : digest) {
        hex.append(String.format("%02x", value));
      }
      return hex.toString();
    } catch (NoSuchAlgorithmException | InvalidKeyException e) {
      throw new IllegalStateException("Could not create HMAC-SHA256 signature",
          e);
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record InquiryResponse(
      String accountId,
      String subscriberFullName,
      long balanceDuePiasters,
      String billState) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record PaymentResponse(
      String clientRef,
      String providerTxId,
      String txState,
      String code,
      String detail) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record ErrorResponse(String txState, String code, String detail) {}
}
