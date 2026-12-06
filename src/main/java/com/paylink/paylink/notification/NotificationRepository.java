package com.paylink.paylink.notification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NotificationRepository
        extends JpaRepository<Notification, UUID> {

    boolean existsByPaymentIdAndTypeAndChannel(
            UUID paymentId,
            NotificationType type,
            NotificationChannel channel
    );

    List<Notification> findByPaymentId(UUID paymentId);
}
