package com.paylink.paylink.biller;

import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;

public interface BillerAdapter {

  String billerCode();

  BillInquiryResult inquire(BillInquiryCommand command);

  BillPaymentResult pay(BillPaymentCommand command);

  BillPaymentResult queryStatus(String paymentReference);
}
