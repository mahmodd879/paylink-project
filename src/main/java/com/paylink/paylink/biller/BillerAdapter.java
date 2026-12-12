package com.paylink.paylink.biller;

public interface BillerAdapter {

  BillerCode supportedBiller();

  BillInquiryResult inquire(String subscriberAccount);

  BillerPaymentResult pay(BillerPaymentRequest request);

  BillerPaymentResult queryStatus(String paymentReference);
}
