package com.paylink.paylink.wallet;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WalletTest {

    @Test
    void getAvailableBalance_shouldSumOnlyAvailableEntries() {

        // Arrange
        Wallet wallet = new Wallet(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "EGP"
        );

        UUID topupId = UUID.randomUUID();

        UUID payment1 = UUID.randomUUID();
        UUID hold1 = UUID.randomUUID();

        UUID payment2 = UUID.randomUUID();
        UUID hold2 = UUID.randomUUID();

        // Initial top-up: +500 AVAILABLE
        wallet.recordEntry(
                createEntry(
                        "500.00",
                        BalanceBucket.AVAILABLE,
                        LedgerEntryType.TOP_UP,
                        null,
                        null,
                        topupId
                )
        );

        // First hold: 100 EGP
        wallet.recordEntry(
                createEntry(
                        "-100.00",
                        BalanceBucket.AVAILABLE,
                        LedgerEntryType.HOLD,
                        payment1,
                        hold1,
                        null
                )
        );

        wallet.recordEntry(
                createEntry(
                        "100.00",
                        BalanceBucket.HELD,
                        LedgerEntryType.HOLD,
                        payment1,
                        hold1,
                        null
                )
        );

        // Second hold: 200 EGP
        wallet.recordEntry(
                createEntry(
                        "-200.00",
                        BalanceBucket.AVAILABLE,
                        LedgerEntryType.HOLD,
                        payment2,
                        hold2,
                        null
                )
        );

        wallet.recordEntry(
                createEntry(
                        "200.00",
                        BalanceBucket.HELD,
                        LedgerEntryType.HOLD,
                        payment2,
                        hold2,
                        null
                )
        );

        // Release the first hold: 100 EGP
        wallet.recordEntry(
                createEntry(
                        "100.00",
                        BalanceBucket.AVAILABLE,
                        LedgerEntryType.HOLD_RELEASE,
                        payment1,
                        hold1,
                        null
                )
        );

        wallet.recordEntry(
                createEntry(
                        "-100.00",
                        BalanceBucket.HELD,
                        LedgerEntryType.HOLD_RELEASE,
                        payment1,
                        hold1,
                        null
                )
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
            UUID paymentId,
            UUID holdId,
            UUID topupId
    ) {
        return new LedgerEntry(
                UUID.randomUUID(),
                new BigDecimal(amount),
                bucket,
                type,
                paymentId,
                holdId,
                topupId,
                "SYSTEM",
                "Wallet transaction test",
                null,
                LocalDateTime.of(2026, 12, 1, 0, 0)
        );
    }
}