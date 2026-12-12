package com.paylink.paylink.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;
import java.util.UUID;

/** The HTTP body of a bill inquiry request (FR-8). */
public record CreateBillInquiryRequest(
        @NotNull UUID customerId,
        @NotBlank @Size(max = 40) String billerCode,
        @NotBlank @Size(max = 40) String serviceCode,
        @NotNull Map<String, String> inputFields
) {
}
