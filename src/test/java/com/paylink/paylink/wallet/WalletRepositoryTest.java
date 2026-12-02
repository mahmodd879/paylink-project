package com.paylink.paylink.wallet;

import com.paylink.paylink.account.AccountHolder;
import com.paylink.paylink.account.HolderType;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class WalletRepositoryTest {

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void findByAccountHolderId_shouldReturnWallet() {

        // Arrange
        UUID walletId = UUID.randomUUID();

        AccountHolder holder = new AccountHolder(
                UUID.randomUUID(),
                HolderType.CUSTOMER,
                "Mona Ahmed",
                "01012345678"
        );

        entityManager.persist(holder);

        Wallet wallet = new Wallet(
                walletId,
                holder.getAccountHolderId(),
                "EGP"
        );

        walletRepository.saveAndFlush(wallet);

        entityManager.clear();

        // Act
        Optional<Wallet> result =
                walletRepository.findByAccountHolderId(
                        holder.getAccountHolderId()
                );

        // Assert
        assertTrue(result.isPresent());
        assertEquals(walletId, result.get().getWalletId());
        assertEquals("EGP", result.get().getCurrency());
    }
}