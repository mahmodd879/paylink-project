package com.paylink.paylink.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TopUpNetCallbackRequest(
    @NotBlank String paymentReference,
    String billerTransactionId,
    @NotBlank String status,
    String errorCode,
    String message) {}
