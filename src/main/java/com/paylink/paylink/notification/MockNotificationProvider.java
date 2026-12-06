package com.paylink.paylink.notification;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/** Simulated provider that can be told to fail (hard case #5). */
public class MockNotificationProvider implements NotificationProvider {

    private final NotificationChannel channel;
    private final boolean initiallyFailing;
    private final AtomicBoolean failing;
    private final AtomicInteger failuresLeft = new AtomicInteger();
    private final List<String> sentMessages = new CopyOnWriteArrayList<>();

    public MockNotificationProvider(
            NotificationChannel channel,
            boolean failing
    ) {
        this.channel = channel;
        this.initiallyFailing = failing;
        this.failing = new AtomicBoolean(failing);
    }

    @Override
    public NotificationChannel channel() {
        return channel;
    }

    @Override
    public void send(UUID customerId, String message) {

        boolean consumedFailure =
                failuresLeft.getAndUpdate(n -> n > 0 ? n - 1 : 0) > 0;

        if (failing.get() || consumedFailure) {
            throw new NotificationDeliveryException(
                    channel + " provider is unavailable"
            );
        }

        sentMessages.add(message);
    }

    /** Every send fails until this is set back to false. */
    public void setFailing(boolean value) {
        failing.set(value);
    }

    /** The next {@code count} sends fail, then the provider recovers. */
    public void failNext(int count) {
        failuresLeft.set(count);
    }

    public List<String> sentMessages() {
        return List.copyOf(sentMessages);
    }

    public void reset() {
        failing.set(initiallyFailing);
        failuresLeft.set(0);
        sentMessages.clear();
    }
}
