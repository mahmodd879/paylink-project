package com.paylink.paylink.wallet;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class HoldTest {

    private Wallet createWallet() {
        return new Wallet(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "EGP"
        );
    }

    @Test
    void createHold_shouldStartAsActive() {

        Hold hold = new Hold(
                UUID.randomUUID(),
                createWallet(),
                UUID.randomUUID(),
                new BigDecimal("150.00")
        );

        assertEquals(HoldStatus.ACTIVE, hold.getStatus());
        assertEquals(new BigDecimal("150.00"), hold.getAmount());
        assertNotNull(hold.getCreatedAt());
        assertNull(hold.getResolvedAt());
    }

    @Test
    void createHold_shouldRejectNonPositiveAmount() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new Hold(
                        UUID.randomUUID(),
                        createWallet(),
                        UUID.randomUUID(),
                        new BigDecimal("0.00")
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new Hold(
                        UUID.randomUUID(),
                        createWallet(),
                        UUID.randomUUID(),
                        new BigDecimal("-50.00")
                )
        );
    }

    @Test
    void capture_shouldChangeStatusAndSetResolvedAt() {

        Hold hold = new Hold(
                UUID.randomUUID(),
                createWallet(),
                UUID.randomUUID(),
                new BigDecimal("150.00")
        );

        hold.capture();

        assertEquals(HoldStatus.CAPTURED, hold.getStatus());
        assertNotNull(hold.getResolvedAt());
    }

    @Test
    void release_shouldChangeStatusAndSetResolvedAt() {

        Hold hold = new Hold(
                UUID.randomUUID(),
                createWallet(),
                UUID.randomUUID(),
                new BigDecimal("150.00")
        );

        hold.release();

        assertEquals(HoldStatus.RELEASED, hold.getStatus());
        assertNotNull(hold.getResolvedAt());
    }

    @Test
    void resolve_shouldRejectAlreadyResolvedHold() {

        Hold hold = new Hold(
                UUID.randomUUID(),
                createWallet(),
                UUID.randomUUID(),
                new BigDecimal("150.00")
        );

        hold.capture();

        assertThrows(
                IllegalStateException.class,
                hold::release
        );
    }
}