package com.paylink.paylink.biller;

import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillStatusQuery;
import com.paylink.paylink.payment.port.BillerPort;
import org.springframework.stereotype.Component;

@Component
public class BillerGateway implements BillerPort {

  private final BillerAdapterRegistry registry;

  public BillerGateway(BillerAdapterRegistry registry) {
    this.registry = registry;
  }

  @Override
  public BillInquiryResult inquire(BillInquiryCommand command) {
    return registry.getAdapter(command.biller().billerCode()).inquire(command);
  }

  @Override
  public BillPaymentResult pay(BillPaymentCommand command) {
    return registry.getAdapter(command.biller().billerCode()).pay(command);
  }

  @Override
  public BillPaymentStatus queryStatus(BillStatusQuery query) {
    return registry.getAdapter(query.billerCode()).queryStatus(query.paymentReference()).status();
  }
}
