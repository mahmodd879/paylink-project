package com.paylink.paylink.biller;

public record BillerPaymentResult(
    BillerOutcomeStatus status,
    String billerTransactionId,
    String errorCode,
    String errorMessage) {

  public enum BillerOutcomeStatus {
    SUCCEEDED,
    PENDING,
    FAILED,
    TIMEOUT
  }

  public static BillerPaymentResult succeeded(String billerTransactionId) {
    return new BillerPaymentResult(BillerOutcomeStatus.SUCCEEDED, billerTransactionId, null, null);
  }

  public static BillerPaymentResult pending(String billerTransactionId) {
    return new BillerPaymentResult(BillerOutcomeStatus.PENDING, billerTransactionId, null, null);
  }

  public static BillerPaymentResult failed(String errorCode, String errorMessage) {
    return new BillerPaymentResult(BillerOutcomeStatus.FAILED, null, errorCode, errorMessage);
  }

  public static BillerPaymentResult timeout() {
    return new BillerPaymentResult(BillerOutcomeStatus.TIMEOUT, null, "TIMEOUT", "Biller did not answer in time");
  }
}
