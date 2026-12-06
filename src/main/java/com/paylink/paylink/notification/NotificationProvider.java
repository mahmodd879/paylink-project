package com.paylink.paylink.notification;

import java.util.UUID;

/** A delivery channel (SMS, email, push). Real providers plug in here. */
public interface NotificationProvider {

    NotificationChannel channel();

    /** @throws NotificationDeliveryException when delivery fails */
    void send(UUID customerId, String message);
}
