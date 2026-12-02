package com.paylink.paylink.wallet;

import com.paylink.paylink.account.AccountHolder;
import com.paylink.paylink.account.HolderType;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class LedgerEntryRepositoryTest {

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private EntityManager entityManager;

    private Wallet createWallet(String phone) {

        AccountHolder holder = new AccountHolder(
                UUID.randomUUID(),
                HolderType.CUSTOMER,
                "Test Customer",
                phone
        );

        entityManager.persist(holder);

        Wallet wallet = new Wallet(
                UUID.randomUUID(),
                holder.getAccountHolderId(),
                "EGP"
        );

        return walletRepository.saveAndFlush(wallet);
    }

    private LedgerEntry createEntry(
            Wallet wallet,
            String amount,
            LocalDateTime createdAt
    ) {

        LedgerEntry entry = new LedgerEntry(
                UUID.randomUUID(),
                new BigDecimal(amount),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null,
                null,
                null,
                "SYSTEM",
                "Repository integration test",
                null,
                createdAt
        );

        entry.assignWallet(wallet);

        return entry;
    }

    @Test
    void findByWalletId_shouldReturnEntriesInAscendingOrder() {

        // Arrange
        Wallet wallet = createWallet("01011111111");
        Wallet anotherWallet = createWallet("01022222222");

        LocalDateTime firstTime =
                LocalDateTime.of(2026, 12, 1, 10, 0);

        LocalDateTime secondTime =
                LocalDateTime.of(2026, 12, 1, 11, 0);

        LocalDateTime thirdTime =
                LocalDateTime.of(2026, 12, 1, 12, 0);

        LedgerEntry firstEntry =
                createEntry(wallet, "100.00", firstTime);

        LedgerEntry secondEntry =
                createEntry(wallet, "200.00", secondTime);

        LedgerEntry otherWalletEntry =
                createEntry(anotherWallet, "300.00", firstTime);

        // Save deliberately out of chronological order
        ledgerEntryRepository.saveAllAndFlush(
                List.of(
                        secondEntry,
                        otherWalletEntry,
                        firstEntry
                )
        );

        entityManager.clear();

        // Act
        List<LedgerEntry> result =
                ledgerEntryRepository.findByWallet_WalletIdOrderByCreatedAtAsc(
                        wallet.getWalletId()
                );

        // Assert
        assertEquals(2, result.size());

        assertEquals(
                firstEntry.getEntryId(),
                result.get(0).getEntryId()
        );

        assertEquals(
                secondEntry.getEntryId(),
                result.get(1).getEntryId()
        );

        assertTrue(
                result.get(0).getCreatedAt()
                        .isBefore(result.get(1).getCreatedAt())
        );
    }

    @Test
    void findByWalletId_shouldReturnEmptyListWhenNoEntriesExist() {

        // Arrange
        Wallet wallet = createWallet("01033333333");

        // Act
        List<LedgerEntry> result =
                ledgerEntryRepository.findByWallet_WalletIdOrderByCreatedAtAsc(
                        wallet.getWalletId()
                );

        // Assert
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }
}