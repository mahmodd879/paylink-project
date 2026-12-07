package com.paylink.paylink.wallet;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TopUpTest {

    private Wallet createWallet() {
        return new Wallet(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "EGP"
        );
    }

    private TopUp createCardTopUp() {
        return new TopUp(
                UUID.randomUUID(),
                createWallet(),
                UUID.randomUUID(),
                null,
                new BigDecimal("500.00"),
                TopUpMethod.SIMULATED_CARD
        );
    }

    @Test
    void createCardTopUp_shouldStartAsPending() {

        TopUp topUp = createCardTopUp();

        assertEquals(TopUpStatus.PENDING, topUp.getStatus());
        assertEquals(TopUpMethod.SIMULATED_CARD, topUp.getMethod());
        assertNull(topUp.getAgentId());
        assertNotNull(topUp.getCreatedAt());
        assertNull(topUp.getConfirmedAt());
    }

    @Test
    void createAgentCashTopUp_shouldRequireAgent() {

        UUID agentId = UUID.randomUUID();

        TopUp topUp = new TopUp(
                UUID.randomUUID(),
                createWallet(),
                UUID.randomUUID(),
                agentId,
                new BigDecimal("200.00"),
                TopUpMethod.AGENT_CASH
        );

        assertEquals(TopUpMethod.AGENT_CASH, topUp.getMethod());
        assertEquals(agentId, topUp.getAgentId());
        assertEquals(TopUpStatus.PENDING, topUp.getStatus());
    }

    @Test
    void createTopUp_shouldRejectNonPositiveAmount() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new TopUp(
                        UUID.randomUUID(),
                        createWallet(),
                        UUID.randomUUID(),
                        null,
                        new BigDecimal("0.00"),
                        TopUpMethod.SIMULATED_CARD
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new TopUp(
                        UUID.randomUUID(),
                        createWallet(),
                        UUID.randomUUID(),
                        null,
                        new BigDecimal("-50.00"),
                        TopUpMethod.SIMULATED_CARD
                )
        );
    }

    @Test
    void createAgentCashTopUp_shouldRejectMissingAgent() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new TopUp(
                        UUID.randomUUID(),
                        createWallet(),
                        UUID.randomUUID(),
                        null,
                        new BigDecimal("100.00"),
                        TopUpMethod.AGENT_CASH
                )
        );
    }

    @Test
    void createCardTopUp_shouldRejectAgentId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new TopUp(
                        UUID.randomUUID(),
                        createWallet(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        new BigDecimal("100.00"),
                        TopUpMethod.SIMULATED_CARD
                )
        );
    }

    @Test
    void markSuccessful_shouldUpdateStatusAndConfirmationTime() {

        TopUp topUp = createCardTopUp();

        topUp.markSuccessful();

        assertEquals(TopUpStatus.SUCCESSFUL, topUp.getStatus());
        assertNotNull(topUp.getConfirmedAt());
    }

    @Test
    void markFailed_shouldUpdateStatusWithoutConfirmationTime() {

        TopUp topUp = createCardTopUp();

        topUp.markFailed();

        assertEquals(TopUpStatus.FAILED, topUp.getStatus());
        assertNull(topUp.getConfirmedAt());
    }

    @Test
    void resolve_shouldRejectAlreadyResolvedTopUp() {

        TopUp topUp = createCardTopUp();

        topUp.markSuccessful();

        assertThrows(
                IllegalStateException.class,
                topUp::markFailed
        );
    }

    @Test
    void createTopUp_shouldRejectMoreThanTwoDecimalPlaces() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new TopUp(
                        UUID.randomUUID(),
                        createWallet(),
                        UUID.randomUUID(),
                        null,
                        new BigDecimal("100.123"),
                        TopUpMethod.SIMULATED_CARD
                )
        );
    }
}