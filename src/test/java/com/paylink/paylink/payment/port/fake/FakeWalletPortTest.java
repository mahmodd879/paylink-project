package com.paylink.paylink.payment.port.fake;

import com.paylink.paylink.wallet.InsufficientFundsException;
import com.paylink.paylink.wallet.WalletBalances;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FakeWalletPortTest {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");
    private static final BigDecimal SEVENTY = new BigDecimal("70.00");
    private static final BigDecimal THIRTY = new BigDecimal("30.00");
    private static final BigDecimal TEN = new BigDecimal("10.00");

    @Test
    void hold_movesMoneyFromAvailableToHeld() {

        UUID walletId = UUID.randomUUID();
        FakeWalletPort wallet = new FakeWalletPort(walletId, HUNDRED);

        UUID holdId = wallet.hold(walletId, THIRTY, UUID.randomUUID());

        WalletBalances balances = wallet.getBalances(walletId);
        assertNotNull(holdId);
        assertEquals(0, SEVENTY.compareTo(balances.availableBalance()));
        assertEquals(0, THIRTY.compareTo(balances.heldBalance()));
    }

    @Test
    void hold_rejectsWhenAvailableBalanceIsTooLow() {

        UUID walletId = UUID.randomUUID();
        FakeWalletPort wallet = new FakeWalletPort(walletId, TEN);

        assertThrows(
                InsufficientFundsException.class,
                () -> wallet.hold(walletId, THIRTY, UUID.randomUUID())
        );

        assertEquals(0, TEN.compareTo(
                wallet.getBalances(walletId).availableBalance()));
        assertEquals(0, BigDecimal.ZERO.compareTo(
                wallet.getBalances(walletId).heldBalance()));
    }

    @Test
    void capture_clearsHeldAndRecordsTheHold() {

        UUID walletId = UUID.randomUUID();
        FakeWalletPort wallet = new FakeWalletPort(walletId, HUNDRED);
        UUID holdId = wallet.hold(walletId, THIRTY, UUID.randomUUID());

        wallet.capture(holdId);

        assertEquals(0, BigDecimal.ZERO.compareTo(
                wallet.getBalances(walletId).heldBalance()));
        assertEquals(0, SEVENTY.compareTo(
                wallet.getBalances(walletId).availableBalance()));
        assertEquals(List.of(holdId), wallet.capturedHolds());
    }

    @Test
    void release_returnsTheHeldMoneyToAvailable() {

        UUID walletId = UUID.randomUUID();
        FakeWalletPort wallet = new FakeWalletPort(walletId, HUNDRED);
        UUID holdId = wallet.hold(walletId, THIRTY, UUID.randomUUID());

        wallet.release(holdId);

        assertEquals(0, HUNDRED.compareTo(
                wallet.getBalances(walletId).availableBalance()));
        assertEquals(0, BigDecimal.ZERO.compareTo(
                wallet.getBalances(walletId).heldBalance()));
        assertEquals(List.of(holdId), wallet.releasedHolds());
    }

    @Test
    void captureTwiceIsRejected() {

        UUID walletId = UUID.randomUUID();
        FakeWalletPort wallet = new FakeWalletPort(walletId, HUNDRED);
        UUID holdId = wallet.hold(walletId, THIRTY, UUID.randomUUID());
        wallet.capture(holdId);

        assertThrows(
                IllegalStateException.class,
                () -> wallet.capture(holdId)
        );
    }
}
