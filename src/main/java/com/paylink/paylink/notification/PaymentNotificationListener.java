package com.paylink.paylink.notification;

import com.paylink.paylink.events.PaymentCompleted;
import com.paylink.paylink.events.PaymentFailed;
import com.paylink.paylink.events.PaymentUnknown;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Observer: Payment Processing publishes events and knows nothing about
 * notifications. AFTER_COMMIT means a notification is only sent once the
 * payment outcome is saved, and a failure here can never undo it.
 * fallbackExecution lets it also run when no transaction is active.
 */
@Component
public class PaymentNotificationListener {

    private static final Logger LOG =
            LoggerFactory.getLogger(PaymentNotificationListener.class);

    private final NotificationDispatcher dispatcher;

    public PaymentNotificationListener(NotificationDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT,
            fallbackExecution = true
    )
    public void onPaymentCompleted(PaymentCompleted event) {
        try {
            dispatcher.dispatch(
                    event.paymentId(),
                    event.customerId(),
                    NotificationType.PAYMENT_COMPLETED,
                    NotificationTemplates.completed(
                            event.reference(),
                            event.amount()
                    )
            );
        } catch (RuntimeException exception) {
            LOG.error("Could not notify for completed payment {}",
                    event.paymentId(), exception);
        }
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT,
            fallbackExecution = true
    )
    public void onPaymentFailed(PaymentFailed event) {
        try {
            dispatcher.dispatch(
                    event.paymentId(),
                    event.customerId(),
                    NotificationType.PAYMENT_FAILED,
                    NotificationTemplates.failed(
                            event.reference(),
                            event.amount(),
                            event.reason()
                    )
            );
        } catch (RuntimeException exception) {
            LOG.error("Could not notify for failed payment {}",
                    event.paymentId(), exception);
        }
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT,
            fallbackExecution = true
    )
    public void onPaymentUnknown(PaymentUnknown event) {
        try {
            dispatcher.dispatch(
                    event.paymentId(),
                    event.customerId(),
                    NotificationType.PAYMENT_UNKNOWN,
                    NotificationTemplates.unknown(
                            event.reference(),
                            event.amount()
                    )
            );
        } catch (RuntimeException exception) {
            LOG.error("Could not notify for unknown payment {}",
                    event.paymentId(), exception);
        }
    }
}
