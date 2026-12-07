package com.paylink.paylink.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;

/**
 * Sends one notification per channel. Each channel is independent
 * (FR-22 AC-03, FR-23 AC-03): a broken provider never stops the others
 * and never touches the payment outcome.
 */
@Service
public class NotificationDispatcher {

    private static final Logger LOG =
            LoggerFactory.getLogger(NotificationDispatcher.class);

    private final NotificationRepository notificationRepository;
    private final List<NotificationProvider> providers;
    private final NotificationProperties properties;
    private final TransactionTemplate requiresNew;

    public NotificationDispatcher(
            NotificationRepository notificationRepository,
            List<NotificationProvider> providers,
            NotificationProperties properties,
            PlatformTransactionManager transactionManager
    ) {
        this.notificationRepository = notificationRepository;
        this.providers = providers;
        this.properties = properties;

        // The listener runs after the payment transaction committed, so
        // our own writes need a transaction of their own.
        this.requiresNew = new TransactionTemplate(transactionManager);
        this.requiresNew.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );
    }

    public void dispatch(
            UUID paymentId,
            UUID customerId,
            NotificationType type,
            String message
    ) {
        for (NotificationProvider provider : providers) {
            try {
                deliver(provider, paymentId, customerId, type, message);
            } catch (RuntimeException exception) {
                LOG.error(
                        "Notification {} for payment {} failed unexpectedly",
                        provider.channel(),
                        paymentId,
                        exception
                );
            }
        }
    }

    private void deliver(
            NotificationProvider provider,
            UUID paymentId,
            UUID customerId,
            NotificationType type,
            String message
    ) {
        NotificationChannel channel = provider.channel();

        // The same event can arrive twice (broker redelivery, retries).
        Notification notification = requiresNew.execute(status -> {

            if (notificationRepository.existsByPaymentIdAndTypeAndChannel(
                    paymentId, type, channel)) {
                return null;
            }

            return notificationRepository.saveAndFlush(new Notification(
                    UUID.randomUUID(),
                    paymentId,
                    customerId,
                    type,
                    channel,
                    message
            ));
        });

        if (notification == null) {
            LOG.info(
                    "Duplicate {} {} for payment {} ignored",
                    type, channel, paymentId
            );
            return;
        }

        int maxAttempts = 1 + properties.maxRetries();

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {

            notification.recordAttempt();

            try {
                provider.send(customerId, message);
                notification.markDelivered();
                break;

            } catch (RuntimeException exception) {
                notification.recordError(exception.getMessage());

                if (attempt == maxAttempts) {
                    notification.markUndelivered();
                } else {
                    pause(properties.retryDelayMs());
                }
            }
        }

        Notification finished = notification;

        requiresNew.executeWithoutResult(status ->
                notificationRepository.saveAndFlush(finished)
        );
    }

    private void pause(long millis) {
        if (millis <= 0) {
            return;
        }

        try {
            Thread.sleep(millis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
