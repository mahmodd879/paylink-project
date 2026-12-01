package com.paylink.paylink.wallet;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WalletTest {

    @Test
    void getAvailableBalance_shouldSumOnlyAvailableEntries() {

        // Arrange
        Wallet wallet = new Wallet(UUID.randomUUID(), "EGP");

        // Initial top-up: +500 AVAILABLE
        wallet.recordEntry(
                createEntry("500.00", BalanceBucket.AVAILABLE,
                        LedgerEntryType.TOP_UP, "TOPUP-1")
        );

        // First hold: 100 EGP
        wallet.recordEntry(
                createEntry("-100.00", BalanceBucket.AVAILABLE,
                        LedgerEntryType.HOLD, "PAY-1")
        );

        wallet.recordEntry(
                createEntry("100.00", BalanceBucket.HELD,
                        LedgerEntryType.HOLD, "PAY-1")
        );

        // Second hold: 200 EGP
        wallet.recordEntry(
                createEntry("-200.00", BalanceBucket.AVAILABLE,
                        LedgerEntryType.HOLD, "PAY-2")
        );

        wallet.recordEntry(
                createEntry("200.00", BalanceBucket.HELD,
                        LedgerEntryType.HOLD, "PAY-2")
        );

        // Release the first hold: 100 EGP
        wallet.recordEntry(
                createEntry("100.00", BalanceBucket.AVAILABLE,
                        LedgerEntryType.HOLD_RELEASE, "PAY-1")
        );

        wallet.recordEntry(
                createEntry("-100.00", BalanceBucket.HELD,
                        LedgerEntryType.HOLD_RELEASE, "PAY-1")
        );

        // Act
        BigDecimal actualBalance = wallet.getAvailableBalance();

        // Assert
        BigDecimal expectedBalance = new BigDecimal("300.00");

        assertEquals(expectedBalance, actualBalance);
    }

    private LedgerEntry createEntry(
            String amount,
            BalanceBucket bucket,
            LedgerEntryType type,
            String reference
    ) {
        return new LedgerEntry(
                UUID.randomUUID(),
                new BigDecimal(amount),
                bucket,
                type,
                reference,
                Instant.parse("2026-12-01T00:00:00Z")
        );
    }
}