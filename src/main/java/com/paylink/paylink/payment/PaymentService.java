package com.paylink.paylink.payment;

/** Orchestrates a bill payment from inquiry to a final outcome (FR-9). */
public interface PaymentService {

    PaymentView pay(PaymentRequest request);
}
