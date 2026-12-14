package com.paylink.paylink.payment.port;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public interface PaymentHistoryPort {

    /** Total of today's payments that count toward the daily limit, fee included. */
    BigDecimal sumToday(UUID customerId);

    /** Number of payments the customer created since the given instant. */
    int countSince(UUID customerId, Instant since);
}