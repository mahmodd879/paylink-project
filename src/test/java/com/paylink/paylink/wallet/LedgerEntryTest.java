package com.paylink.paylink.wallet;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** FR-5 / Q-17: ledger entries are valid, signed and never zero. */
class LedgerEntryTest {

    private static LedgerEntry entry(
            BigDecimal amount,
            LedgerEntryType type,
            UUID adjustmentOfEntryId,
            String createdBy,
            String reason
    ) {
        return new LedgerEntry(
                UUID.randomUUID(),
                amount,
                BalanceBucket.AVAILABLE,
                type,
                null,
                null,
                null,
                createdBy,
                reason,
                adjustmentOfEntryId,
                LocalDateTime.now()
        );
    }

    private static LedgerEntry validEntry() {
        return entry(
                new BigDecimal("10.00"),
                LedgerEntryType.TOP_UP,
                null,
                "SYSTEM",
                "Top-up"
        );
    }

    @Test
    void validEntryKeepsItsValues() {

        LedgerEntry entry = validEntry();

        assertEquals(0, new BigDecimal("10.00").compareTo(entry.getAmount()));
        assertEquals(BalanceBucket.AVAILABLE, entry.getBalanceBucket());
        assertEquals(LedgerEntryType.TOP_UP, entry.getType());
        assertEquals("SYSTEM", entry.getCreatedBy());
        assertEquals("Top-up", entry.getReason());
        assertNull(entry.getAdjustmentOfEntryId());
    }

    @Test
    void negativeAmountIsAllowedBecauseEntriesAreSigned() {

        assertDoesNotThrow(() -> entry(
                new BigDecimal("-10.00"),
                LedgerEntryType.HOLD,
                null,
                "SYSTEM",
                "Hold"
        ));
    }

    @Test
    void zeroAmountIsRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> entry(
                        BigDecimal.ZERO,
                        LedgerEntryType.TOP_UP,
                        null,
                        "SYSTEM",
                        "Zero"
                )
        );
    }

    @Test
    void amountWithMoreThanTwoDecimalsIsRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> entry(
                        new BigDecimal("10.001"),
                        LedgerEntryType.TOP_UP,
                        null,
                        "SYSTEM",
                        "Too precise"
                )
        );
    }

    @Test
    void amountBeyondNumericPrecisionIsRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> entry(
                        new BigDecimal("1".repeat(18) + ".00"),
                        LedgerEntryType.TOP_UP,
                        null,
                        "SYSTEM",
                        "Too large"
                )
        );
    }

    @Test
    void blankCreatedByIsRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> entry(
                        new BigDecimal("10.00"),
                        LedgerEntryType.TOP_UP,
                        null,
                        " ",
                        "Top-up"
                )
        );
    }

    @Test
    void createdByLongerThan50CharactersIsRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> entry(
                        new BigDecimal("10.00"),
                        LedgerEntryType.TOP_UP,
                        null,
                        "x".repeat(51),
                        "Top-up"
                )
        );
    }

    @Test
    void blankReasonIsRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> entry(
                        new BigDecimal("10.00"),
                        LedgerEntryType.TOP_UP,
                        null,
                        "SYSTEM",
                        " "
                )
        );
    }

    @Test
    void reasonLongerThan255CharactersIsRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> entry(
                        new BigDecimal("10.00"),
                        LedgerEntryType.TOP_UP,
                        null,
                        "SYSTEM",
                        "x".repeat(256)
                )
        );
    }

    @Test
    void missingRequiredValuesAreRejected() {

        assertThrows(
                NullPointerException.class,
                () -> entry(
                        null,
                        LedgerEntryType.TOP_UP,
                        null,
                        "SYSTEM",
                        "Top-up"
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> entry(
                        new BigDecimal("10.00"),
                        null,
                        null,
                        "SYSTEM",
                        "Top-up"
                )
        );
    }

    @Test
    void adjustmentMustReferenceTheOriginalEntry() {

        assertThrows(
                IllegalArgumentException.class,
                () -> entry(
                        new BigDecimal("-5.00"),
                        LedgerEntryType.ADJUSTMENT,
                        null,
                        "support-1",
                        "Correction"
                )
        );
    }

    @Test
    void adjustmentWithOriginalEntryIsAccepted() {

        UUID originalId = UUID.randomUUID();

        LedgerEntry adjustment = entry(
                new BigDecimal("-5.00"),
                LedgerEntryType.ADJUSTMENT,
                originalId,
                "support-1",
                "Correction"
        );

        assertEquals(originalId, adjustment.getAdjustmentOfEntryId());
    }

    @Test
    void entryCanBeAssignedToTheSameWalletTwice() {

        LedgerEntry entry = validEntry();
        Wallet wallet = new Wallet(UUID.randomUUID(), UUID.randomUUID(), "EGP");

        entry.assignWallet(wallet);

        assertDoesNotThrow(() -> entry.assignWallet(wallet));
        assertSame(wallet, entry.getWallet());
    }

    @Test
    void entryCannotMoveToAnotherWallet() {

        LedgerEntry entry = validEntry();

        entry.assignWallet(
                new Wallet(UUID.randomUUID(), UUID.randomUUID(), "EGP")
        );

        assertThrows(
                IllegalStateException.class,
                () -> entry.assignWallet(
                        new Wallet(UUID.randomUUID(), UUID.randomUUID(), "EGP")
                )
        );
    }
}