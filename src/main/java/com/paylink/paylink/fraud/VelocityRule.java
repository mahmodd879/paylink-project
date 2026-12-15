package com.paylink.paylink.fraud;

import com.paylink.paylink.payment.port.FraudCheckRequest;
import com.paylink.paylink.payment.port.FraudDecision;
import com.paylink.paylink.payment.port.PaymentHistoryPort;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiConsumer;

public class VelocityRule implements FraudRule {

    private final PaymentHistoryPort history;
    private final BiConsumer<UUID, Instant> blocker;
    private final Clock clock;
    private final int maxPayments;
    private final Duration window;
    private final Duration blockDuration;

    public VelocityRule(PaymentHistoryPort history,
                        BiConsumer<UUID, Instant> blocker,
                        Clock clock,
                        int maxPayments,
                        Duration window,
                        Duration blockDuration) {
        this.history = Objects.requireNonNull(history, "history must not be null");
        this.blocker = Objects.requireNonNull(blocker, "blocker must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.maxPayments = maxPayments;
        this.window = Objects.requireNonNull(window, "window must not be null");
        this.blockDuration = Objects.requireNonNull(blockDuration, "blockDuration must not be null");
    }

    @Override
    public FraudDecision check(FraudCheckRequest request) {
        Instant now = clock.instant();
        int count = history.countSince(request.customerId(), now.minus(window));

        if (count > maxPayments) {
            blocker.accept(request.customerId(), now.plus(blockDuration));
            return FraudDecision.reject(
                    "Too many payments in a short time. Try again in "
                            + blockDuration.toMinutes() + " minutes");
        }
        return FraudDecision.allow();
    }
}