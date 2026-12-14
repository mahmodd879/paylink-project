package com.paylink.paylink.payment.inquiry;

import com.paylink.paylink.payment.port.BillerKey;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/** The inquiry result shown to the customer before paying. */
public record BillInquiryView(
        UUID inquiryId,
        BillerKey biller,
        BigDecimal billAmount,
        BigDecimal fee,
        BigDecimal total,
        LocalDateTime expiresAt
) {

    public BillInquiryView {
        Objects.requireNonNull(inquiryId, "inquiryId");
        Objects.requireNonNull(biller, "biller");
        Objects.requireNonNull(billAmount, "billAmount");
        Objects.requireNonNull(fee, "fee");
        Objects.requireNonNull(total, "total");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }
}
