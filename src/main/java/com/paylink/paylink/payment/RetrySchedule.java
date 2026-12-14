package com.paylink.paylink.payment;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * The delays between status checks for an {@link PaymentState#UNKNOWN}
 * payment (FR-13). The default is 1, 5 and 15 minutes.
 */
public record RetrySchedule(List<Duration> delays) {

    public RetrySchedule {
        Objects.requireNonNull(delays, "delays");

        if (delays.isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one retry delay is required"
            );
        }

        for (Duration delay : delays) {
            Objects.requireNonNull(delay, "delay");

            if (delay.isNegative() || delay.isZero()) {
                throw new IllegalArgumentException(
                        "Retry delays must be positive"
                );
            }
        }

        delays = List.copyOf(delays);
    }

    /** Returns how many status checks are allowed. */
    public int maxAttempts() {
        return delays.size();
    }

    /** Returns the delay that precedes the given zero-based attempt. */
    public Duration delayAt(int attempt) {
        return delays.get(attempt);
    }

    public static RetrySchedule defaultSchedule() {
        return new RetrySchedule(List.of(
                Duration.ofMinutes(1),
                Duration.ofMinutes(5),
                Duration.ofMinutes(15)
        ));
    }
}
