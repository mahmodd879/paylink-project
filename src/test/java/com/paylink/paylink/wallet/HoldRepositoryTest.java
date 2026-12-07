package com.paylink.paylink.wallet;

import com.paylink.paylink.account.AccountHolder;
import com.paylink.paylink.account.HolderType;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class HoldRepositoryTest {

    @Autowired
    private HoldRepository holdRepository;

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

    private Hold createHold(Wallet wallet) {

        return new Hold(
                UUID.randomUUID(),
                wallet,
                UUID.randomUUID(),
                new BigDecimal("150.00")
        );
    }

    @Test
    void findByWallet_WalletId_shouldReturnHoldsForSpecificWallet() {

        // Arrange
        Wallet wallet = createWallet("01011111111");
        Wallet anotherWallet = createWallet("01022222222");

        Hold firstHold = createHold(wallet);
        Hold secondHold = createHold(wallet);
        Hold anotherWalletHold = createHold(anotherWallet);

        holdRepository.saveAllAndFlush(
                List.of(
                        firstHold,
                        anotherWalletHold,
                        secondHold
                )
        );

        entityManager.clear();

        // Act
        List<Hold> result = holdRepository.findByWallet_WalletId(
                wallet.getWalletId()
        );

        // Assert
        assertEquals(2, result.size());

        assertTrue(
                result.stream().anyMatch(
                        hold -> hold.getHoldId().equals(firstHold.getHoldId())
                )
        );

        assertTrue(
                result.stream().anyMatch(
                        hold -> hold.getHoldId().equals(secondHold.getHoldId())
                )
        );
    }

    @Test
    void findByPaymentId_shouldReturnMatchingHold() {

        // Arrange
        Wallet wallet = createWallet("01033333333");
        Hold hold = createHold(wallet);

        holdRepository.saveAndFlush(hold);

        entityManager.clear();

        // Act
        Optional<Hold> result = holdRepository.findByPaymentId(
                hold.getPaymentId()
        );

        // Assert
        assertTrue(result.isPresent());

        assertEquals(
                hold.getHoldId(),
                result.get().getHoldId()
        );
    }

    @Test
    void findByStatus_shouldReturnHoldsWithMatchingStatus() {

        // Arrange
        Wallet wallet = createWallet("01044444444");

        Hold activeHold = createHold(wallet);

        Hold capturedHold = createHold(wallet);
        capturedHold.capture();

        Hold releasedHold = createHold(wallet);
        releasedHold.release();

        holdRepository.saveAllAndFlush(
                List.of(
                        activeHold,
                        capturedHold,
                        releasedHold
                )
        );

        entityManager.clear();

        // Act
        List<Hold> activeHolds =
                holdRepository.findByStatus(HoldStatus.ACTIVE);

        List<Hold> capturedHolds =
                holdRepository.findByStatus(HoldStatus.CAPTURED);

        List<Hold> releasedHolds =
                holdRepository.findByStatus(HoldStatus.RELEASED);

        // Assert
        assertEquals(1, activeHolds.size());
        assertEquals(1, capturedHolds.size());
        assertEquals(1, releasedHolds.size());

        assertEquals(
                activeHold.getHoldId(),
                activeHolds.get(0).getHoldId()
        );

        assertEquals(
                capturedHold.getHoldId(),
                capturedHolds.get(0).getHoldId()
        );

        assertEquals(
                releasedHold.getHoldId(),
                releasedHolds.get(0).getHoldId()
        );
    }
}