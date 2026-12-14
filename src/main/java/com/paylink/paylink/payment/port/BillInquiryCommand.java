package com.paylink.paylink.payment.port;

import java.util.Map;
import java.util.Objects;

/** Everything the biller needs to answer a bill inquiry (FR-8). */
public record BillInquiryCommand(
        BillerKey biller,
        Map<String, String> inputFields
) {

    public BillInquiryCommand {
        Objects.requireNonNull(biller, "biller");
        Objects.requireNonNull(inputFields, "inputFields");
        inputFields = Map.copyOf(inputFields);
    }
}
