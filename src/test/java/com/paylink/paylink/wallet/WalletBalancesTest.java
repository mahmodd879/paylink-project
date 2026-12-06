package com.paylink.paylink.wallet;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** NFR-01: a wallet balance can never be negative. */
class WalletBalancesTest {

    private static final BigDecimal TEN = new BigDecimal("10.00");

    @Test
    void validBalancesKeepTheirValues() {

        WalletBalances balances = new WalletBalances(
                new BigDecimal("70.00"),
                new BigDecimal("30.00"),
                "EGP"
        );

        assertEquals(0, new BigDecimal("70.00")
                .compareTo(balances.availableBalance()));
        assertEquals(0, new BigDecimal("30.00")
                .compareTo(balances.heldBalance()));
        assertEquals("EGP", balances.currency());
    }

    @Test
    void zeroBalancesAreAllowed() {

        assertDoesNotThrow(() -> new WalletBalances(
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                "EGP"
        ));
    }

    @Test
    void negativeAvailableBalanceIsRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new WalletBalances(
                        new BigDecimal("-0.01"),
                        TEN,
                        "EGP"
                )
        );
    }

    @Test
    void negativeHeldBalanceIsRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new WalletBalances(
                        TEN,
                        new BigDecimal("-0.01"),
                        "EGP"
                )
        );
    }

    @Test
    void missingBalancesAreRejected() {

        assertThrows(
                NullPointerException.class,
                () -> new WalletBalances(null, TEN, "EGP")
        );

        assertThrows(
                NullPointerException.class,
                () -> new WalletBalances(TEN, null, "EGP")
        );
    }

    @Test
    void currencyMustHaveExactlyThreeCharacters() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new WalletBalances(TEN, TEN, null)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new WalletBalances(TEN, TEN, "EG")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new WalletBalances(TEN, TEN, "EGPP")
        );
    }
}