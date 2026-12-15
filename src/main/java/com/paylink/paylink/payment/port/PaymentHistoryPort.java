package com.paylink.paylink.payment.port;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public interface PaymentHistoryPort {

    /**
     * Total of the customer's earlier payments today that count toward the
     * daily limit: COMPLETED and in-flight payments (FUNDS_HELD,
     * SENT_TO_BILLER, UNKNOWN). Rejected, failed and refunded payments are
     * not counted, and the payment being checked is not counted either,
     * because the caller adds its amount itself.
     */
    BigDecimal sumToday(UUID customerId);

    /**
     * Number of the customer's payments created since the given instant,
     * including the payment being checked. The velocity rule rejects when
     * this number is greater than the allowed maximum.
     */
    int countSince(UUID customerId, Instant since);
}