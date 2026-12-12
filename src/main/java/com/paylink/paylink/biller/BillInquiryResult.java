package com.paylink.paylink.biller;

import java.math.BigDecimal;

public record BillInquiryResult(
    BillerCode billerCode,
    String subscriberAccount,
    String subscriberName,
    BigDecimal amountDue,
    boolean due) {}
