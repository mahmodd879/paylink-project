package com.paylink.paylink.notification;

import com.paylink.paylink.events.PaymentCompleted;
import com.paylink.paylink.events.PaymentFailed;
import com.paylink.paylink.events.PaymentUnknown;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** FR-22, FR-23 and hard case #5 (a notification provider is down). */
@SpringBootTest
class NotificationIntegrationTest {

    @Autowired
    private ApplicationEventPublisher publisher;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    @Qualifier("smsProvider")
    private MockNotificationProvider sms;

    @Autowired
    @Qualifier("emailProvider")
    private MockNotificationProvider email;

    @Autowired
    @Qualifier("pushProvider")
    private MockNotificationProvider push;

    private final List<UUID> paymentIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        for (UUID paymentId : paymentIds) {
            jdbcTemplate.update(
                    "DELETE FROM notification WHERE payment_id = ?",
                    paymentId
            );
        }

        paymentIds.clear();

        sms.reset();
        email.reset();
        push.reset();
    }

    @Test
    void completedPayment_shouldNotifyOnAllThreeChannels() {

        UUID paymentId = newPaymentId();

        publishCompleted(paymentId, "PAY-100");

        for (String channel : List.of("SMS", "EMAIL", "PUSH")) {
            Map<String, Object> row = row(paymentId, channel);

            assertEquals("DELIVERED", row.get("status"));
            assertEquals(1, row.get("attempts"));
        }

        assertEquals(1, sms.sentMessages().size());
        assertEquals(1, email.sentMessages().size());
        assertEquals(1, push.sentMessages().size());

        assertTrue(sms.sentMessages().get(0).contains("PAY-100"));
    }

    @Test
    void failedPayment_shouldTellTheReasonAndThatFundsWereReleased() {

        UUID paymentId = newPaymentId();

        publisher.publishEvent(new PaymentFailed(
                paymentId,
                UUID.randomUUID(),
                "PAY-200",
                new BigDecimal("352.50"),
                "Biller rejected the payment",
                LocalDateTime.now()
        ));

        String message = sms.sentMessages().get(0);

        assertTrue(message.contains("PAY-200"));
        assertTrue(message.contains("Biller rejected the payment"));
        assertTrue(message.contains("released"));

        assertEquals("DELIVERED", row(paymentId, "SMS").get("status"));
    }

    @Test
    void smsProviderDown_shouldRetryThreeTimesThenMarkUndelivered() {

        UUID paymentId = newPaymentId();

        sms.setFailing(true);

        // Hard case #5: the payment side must not notice anything.
        assertDoesNotThrow(() -> publishCompleted(paymentId, "PAY-300"));

        Map<String, Object> smsRow = row(paymentId, "SMS");

        assertEquals("UNDELIVERED", smsRow.get("status"));
        assertEquals(4, smsRow.get("attempts"));
        assertTrue(smsRow.get("last_error").toString().contains("SMS"));

        // The other channels are independent.
        assertEquals("DELIVERED", row(paymentId, "EMAIL").get("status"));
        assertEquals("DELIVERED", row(paymentId, "PUSH").get("status"));
    }

    @Test
    void temporaryFailure_shouldBeDeliveredByARetry() {

        UUID paymentId = newPaymentId();

        sms.failNext(2);

        publishCompleted(paymentId, "PAY-400");

        Map<String, Object> smsRow = row(paymentId, "SMS");

        assertEquals("DELIVERED", smsRow.get("status"));
        assertEquals(3, smsRow.get("attempts"));
        assertEquals(1, sms.sentMessages().size());
    }

    @Test
    void oneFailingChannel_shouldNotStopTheOthers() {

        UUID paymentId = newPaymentId();

        push.setFailing(true);

        publishCompleted(paymentId, "PAY-500");

        assertEquals("UNDELIVERED", row(paymentId, "PUSH").get("status"));
        assertEquals("DELIVERED", row(paymentId, "SMS").get("status"));
        assertEquals("DELIVERED", row(paymentId, "EMAIL").get("status"));
    }

    @Test
    void duplicateEvent_shouldNotNotifyTwice() {

        UUID paymentId = newPaymentId();
        UUID customerId = UUID.randomUUID();

        PaymentCompleted event = new PaymentCompleted(
                paymentId,
                customerId,
                "PAY-600",
                new BigDecimal("100.00"),
                LocalDateTime.now()
        );

        publisher.publishEvent(event);
        publisher.publishEvent(event);

        assertEquals(1, sms.sentMessages().size());
        assertEquals(1, email.sentMessages().size());
        assertEquals(1, push.sentMessages().size());

        assertEquals(
                3,
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM notification "
                                + "WHERE payment_id = ?",
                        Integer.class,
                        paymentId
                )
        );
    }

    @Test
    void unknownPayment_shouldNotifyThatItIsStillProcessing() {

        UUID paymentId = newPaymentId();

        publisher.publishEvent(new PaymentUnknown(
                paymentId,
                UUID.randomUUID(),
                "PAY-700",
                new BigDecimal("205.00"),
                "Biller did not confirm the payment",
                LocalDateTime.now()
        ));

        String message = sms.sentMessages().get(0);

        assertTrue(message.contains("PAY-700"));
        assertTrue(message.contains("held"));

        for (String channel : List.of("SMS", "EMAIL", "PUSH")) {
            assertEquals("DELIVERED", row(paymentId, channel).get("status"));
        }
    }

    private UUID newPaymentId() {
        UUID paymentId = UUID.randomUUID();
        paymentIds.add(paymentId);
        return paymentId;
    }

    private void publishCompleted(UUID paymentId, String reference) {
        publisher.publishEvent(new PaymentCompleted(
                paymentId,
                UUID.randomUUID(),
                reference,
                new BigDecimal("352.50"),
                LocalDateTime.now()
        ));
    }

    private Map<String, Object> row(UUID paymentId, String channel) {
        return jdbcTemplate.queryForMap(
                """
                SELECT status, attempts, last_error
                FROM notification
                WHERE payment_id = ? AND channel = ?
                """,
                paymentId,
                channel
        );
    }
}
