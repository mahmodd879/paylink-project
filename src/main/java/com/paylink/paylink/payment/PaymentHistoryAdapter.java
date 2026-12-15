package com.paylink.paylink.payment;

import com.paylink.paylink.payment.port.PaymentHistoryPort;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class PaymentHistoryAdapter implements PaymentHistoryPort {

    private static final List<PaymentState> COUNTED_STATES = List.of(
            PaymentState.COMPLETED,
            PaymentState.FUNDS_HELD,
            PaymentState.SENT_TO_BILLER,
            PaymentState.UNKNOWN);

    private final PaymentRepository payments;
    private final Clock clock;

    public PaymentHistoryAdapter(PaymentRepository payments, Clock clock) {
        this.payments = Objects.requireNonNull(payments, "payments must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @Override
    public BigDecimal sumToday(UUID customerId) {
        LocalDateTime startOfDay = LocalDateTime.now(clock).toLocalDate().atStartOfDay();
        return payments.sumTotalSince(customerId, startOfDay, COUNTED_STATES);
    }

    @Override
    public int countSince(UUID customerId, Instant since) {
        LocalDateTime from = LocalDateTime.ofInstant(since, clock.getZone());
        return (int) payments.countCreatedSince(customerId, from);
    }
}