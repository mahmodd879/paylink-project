package com.paylink.paylink.biller;

import java.math.BigDecimal;

public record BillerPaymentRequest(
    String paymentReference,
    String subscriberAccount,
    BigDecimal amount) {}
