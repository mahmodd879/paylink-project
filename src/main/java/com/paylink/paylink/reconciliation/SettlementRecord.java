package com.paylink.paylink.reconciliation;

import java.math.BigDecimal;

public record SettlementRecord(
        String paymentReference,
        String billerCode,
        BigDecimal billAmount
) {}