package com.paylink.paylink.payment;

import com.paylink.paylink.payment.inquiry.BillAmounts;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID WALLET_ID = UUID.randomUUID();
    private static final UUID AGENT_ID = UUID.randomUUID();
    private static final UUID SERVICE_ID = UUID.randomUUID();
    private static final UUID INQUIRY_ID = UUID.randomUUID();
    private static final UUID HOLD_ID = UUID.randomUUID();
    private static final LocalDateTime CREATED_AT =
            LocalDateTime.of(2026, 12, 10, 10, 0);

    private Payment payment() {
        return new Payment(
                UUID.randomUUID(),
                "PAY-1",
                "idem-1",
                "hash-1",
                CUSTOMER_ID,
                WALLET_ID,
                AGENT_ID,
                SERVICE_ID,
                INQUIRY_ID,
                amounts(),
                CREATED_AT
        );
    }

    private BillAmounts amounts() {
        return new BillAmounts(
                new BigDecimal("200.00"),
                new BigDecimal("5.00"),
                new BigDecimal("205.00")
        );
    }

    private Payment sentToBiller() {
        Payment payment = payment();
        payment.markFundsHeld(HOLD_ID, CREATED_AT.plusSeconds(1));
        payment.markSentToBiller(CREATED_AT.plusSeconds(2));
        return payment;
    }

    @Test
    void create_startsInitiated() {

        Payment payment = payment();

        assertEquals(PaymentState.INITIATED, payment.getState());
        assertEquals(CUSTOMER_ID, payment.getCustomerId());
        assertEquals(WALLET_ID, payment.getWalletId());
        assertEquals(AGENT_ID, payment.getAgentId());
        assertNull(payment.getFailureReason());
        assertNull(payment.getBillerReference());
        assertEquals(CREATED_AT, payment.getCreatedAt());
        assertEquals(CREATED_AT, payment.getUpdatedAt());
    }

    @Test
    void idempotencyExpiresAt_addsTheConfiguredRetentionToCreatedAt() {

        Payment payment = payment();

        assertEquals(
                CREATED_AT.plusHours(24),
                payment.idempotencyExpiresAt(Duration.ofHours(24))
        );
    }

    @Test
    void holdThenSendThenComplete() {

        Payment payment = payment();

        payment.markFundsHeld(HOLD_ID, CREATED_AT.plusSeconds(1));
        assertEquals(PaymentState.FUNDS_HELD, payment.getState());
        assertEquals(HOLD_ID, payment.getHoldId());

        payment.markSentToBiller(CREATED_AT.plusSeconds(2));
        assertEquals(PaymentState.SENT_TO_BILLER, payment.getState());

        payment.markCompleted("BILLER-1", CREATED_AT.plusSeconds(3));
        assertEquals(PaymentState.COMPLETED, payment.getState());
        assertEquals("BILLER-1", payment.getBillerReference());
        assertTrue(payment.isFinal());
    }

    @Test
    void cannotCompleteBeforeTheHold() {

        assertThrows(
                InvalidPaymentTransitionException.class,
                () -> payment().markCompleted("BILLER-1", CREATED_AT)
        );
    }

    @Test
    void reject_isOnlyAllowedBeforeTheHold() {

        Payment payment = payment();
        payment.reject("fraud", CREATED_AT);

        assertEquals(PaymentState.REJECTED, payment.getState());
        assertEquals("fraud", payment.getFailureReason());
        assertTrue(payment.isFinal());
    }

    @Test
    void cannotRejectAfterMoneyWasHeld() {

        Payment payment = sentToBiller();

        assertThrows(
                InvalidPaymentTransitionException.class,
                () -> payment.reject("late", CREATED_AT)
        );
    }

    @Test
    void failedMustBeRefundedBeforeItCloses() {

        Payment payment = sentToBiller();

        payment.markFailed("biller refused", CREATED_AT);
        assertEquals(PaymentState.FAILED, payment.getState());
        assertEquals("biller refused", payment.getFailureReason());

        payment.markRefunded(CREATED_AT);
        assertEquals(PaymentState.REFUNDED, payment.getState());
        assertTrue(payment.isFinal());
        assertThrows(
                InvalidPaymentTransitionException.class,
                () -> payment.markCompleted("late", CREATED_AT)
        );
    }

    @Test
    void unknownCanResolveLater() {

        Payment payment = sentToBiller();

        payment.markUnknown("timeout", CREATED_AT);
        assertEquals(PaymentState.UNKNOWN, payment.getState());
        assertEquals("timeout", payment.getFailureReason());

        payment.markCompleted("BILLER-1", CREATED_AT);
        assertEquals(PaymentState.COMPLETED, payment.getState());
    }

    @Test
    void unknownCannotBeRefundedAutomatically() {

        Payment payment = sentToBiller();
        payment.markUnknown("timeout", CREATED_AT);

        assertThrows(
                InvalidPaymentTransitionException.class,
                () -> payment.markRefunded(CREATED_AT)
        );
    }

    @Test
    void cannotHoldFundsTwice() {

        Payment payment = payment();
        payment.markFundsHeld(HOLD_ID, CREATED_AT);

        assertThrows(
                InvalidPaymentTransitionException.class,
                () -> payment.markFundsHeld(
                        UUID.randomUUID(),
                        CREATED_AT
                )
        );
    }

    @Test
    void markUnknown_keepsTheFirstUnknownTime() {

        Payment payment = sentToBiller();

        payment.markUnknown("timeout", CREATED_AT);
        assertEquals(CREATED_AT, payment.getUnknownAt());

        payment.markUnknown("still unknown", CREATED_AT.plusMinutes(5));
        assertEquals(CREATED_AT, payment.getUnknownAt());
    }

    @Test
    void advanceRetry_incrementsTheCounter() {

        Payment payment = sentToBiller();
        payment.markUnknown("timeout", CREATED_AT);

        payment.advanceRetry();
        payment.advanceRetry();

        assertEquals(2, payment.getRetryCount());
    }

    @Test
    void advanceRetry_isOnlyAllowedWhileUnknown() {

        assertThrows(
                InvalidPaymentTransitionException.class,
                () -> payment().advanceRetry()
        );
    }
}
