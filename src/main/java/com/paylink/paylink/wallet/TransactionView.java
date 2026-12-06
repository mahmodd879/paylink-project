package com.paylink.paylink.wallet;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record TransactionView(
        UUID entryId,
        LedgerEntryType type,
        BalanceBucket bucket,
        BigDecimal amount,
        String reason,
        LocalDateTime createdAt
) {
}