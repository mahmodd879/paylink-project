package com.paylink.paylink.payment;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RetryScheduleTest {

    @Test
    void defaultScheduleUsesOneFiveAndFifteenMinutes() {

        RetrySchedule schedule = RetrySchedule.defaultSchedule();

        assertEquals(3, schedule.maxAttempts());
        assertEquals(Duration.ofMinutes(1), schedule.delayAt(0));
        assertEquals(Duration.ofMinutes(5), schedule.delayAt(1));
        assertEquals(Duration.ofMinutes(15), schedule.delayAt(2));
    }

    @Test
    void emptyScheduleIsRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RetrySchedule(List.of())
        );
    }

    @Test
    void nonPositiveDelaysAreRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RetrySchedule(List.of(Duration.ZERO))
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new RetrySchedule(List.of(Duration.ofMinutes(-1)))
        );
    }
}
