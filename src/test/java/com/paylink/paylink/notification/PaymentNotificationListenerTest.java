package com.paylink.paylink.notification;

import com.paylink.paylink.events.PaymentUnknown;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** FR-14 follow-up: an UNKNOWN payment notifies just like its siblings. */
class PaymentNotificationListenerTest {

    private final NotificationDispatcher dispatcher =
            mock(NotificationDispatcher.class);
    private final PaymentNotificationListener listener =
            new PaymentNotificationListener(dispatcher);

    @Test
    void unknownPayment_tellsTheCustomerThePaymentIsStillProcessing() {

        UUID paymentId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();

        listener.onPaymentUnknown(new PaymentUnknown(
                paymentId,
                customerId,
                "PAY-900",
                new BigDecimal("205.00"),
                "Biller did not confirm the payment",
                LocalDateTime.now()
        ));

        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);

        verify(dispatcher).dispatch(
                eq(paymentId),
                eq(customerId),
                eq(NotificationType.PAYMENT_UNKNOWN),
                message.capture()
        );

        assertTrue(message.getValue().contains("PAY-900"));
        assertTrue(message.getValue().contains("still"));
        assertTrue(message.getValue().contains("held"));
    }

    @Test
    void dispatcherFailure_neverReachesThePayment() {

        doThrow(new IllegalStateException("provider down"))
                .when(dispatcher)
                .dispatch(
                        any(),
                        any(),
                        any(NotificationType.class),
                        anyString()
                );

        assertDoesNotThrow(() -> listener.onPaymentUnknown(new PaymentUnknown(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "PAY-901",
                new BigDecimal("100.00"),
                "Biller did not confirm the payment",
                LocalDateTime.now()
        )));
    }
}
