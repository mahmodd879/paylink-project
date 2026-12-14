package com.paylink.paylink.api;

public record TopUpNetCallbackResponse(
    String paymentReference,
    String outcome) {}
