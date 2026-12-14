package com.paylink.paylink.payment.inquiry;

import com.paylink.paylink.payment.port.BillerKey;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** The customer's request to inquire about a bill (FR-8). */
public record BillInquiryRequest(
        UUID customerId,
        BillerKey biller,
        Map<String, String> inputFields
) {

    public BillInquiryRequest {
        Objects.requireNonNull(customerId, "customerId");
        Objects.requireNonNull(biller, "biller");
        Objects.requireNonNull(inputFields, "inputFields");
        inputFields = Map.copyOf(inputFields);
    }
}
