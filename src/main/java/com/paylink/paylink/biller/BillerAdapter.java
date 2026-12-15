package com.paylink.paylink.biller;

public interface BillerAdapter {

  BillerCode supportedBiller();

  default String accountFieldName() {
    return "accountNumber";
  }

  BillInquiryResult inquire(String subscriberAccount);

  BillerPaymentResult pay(BillerPaymentRequest request);

  BillerPaymentResult queryStatus(String paymentReference);
}
