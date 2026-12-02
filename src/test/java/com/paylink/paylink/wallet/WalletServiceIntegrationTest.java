package com.paylink.paylink.wallet;

import com.paylink.paylink.account.AccountHolder;
import com.paylink.paylink.account.HolderType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class WalletServiceIntegrationTest {

    @Autowired
    private WalletService walletService;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Autowired
    private HoldRepository holdRepository;

    @Autowired
    private EntityManager entityManager;

    private Wallet wallet;

    @BeforeEach
    void setUp() {
        UUID accountHolderId = UUID.randomUUID();

        AccountHolder accountHolder = new AccountHolder(
                accountHolderId,
                HolderType.CUSTOMER,
                "Test Customer",
                "010" + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 8)
        );

        entityManager.persist(accountHolder);

        wallet = new Wallet(
                UUID.randomUUID(),
                accountHolderId,
                "EGP"
        );

        walletRepository.saveAndFlush(wallet);
    }

    @Test
    void release_shouldReturnHeldAmountToAvailable() {

        createLedgerEntry(
                new BigDecimal("100.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        entityManager.flush();

        UUID holdId = walletService.hold(
                wallet.getWalletId(),
                new BigDecimal("30.00"),
                UUID.randomUUID()
        );

        entityManager.flush();

        walletService.release(holdId);

        entityManager.flush();
        entityManager.clear();

        Hold hold = holdRepository.findById(holdId).orElseThrow();

        assertEquals(HoldStatus.RELEASED, hold.getStatus());
        assertNotNull(hold.getResolvedAt());

        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        assertEquals(
                0,
                new BigDecimal("100.00")
                        .compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(balances.heldBalance())
        );

        List<LedgerEntry> releaseEntries =
                ledgerEntryRepository
                        .findByWallet_WalletIdOrderByCreatedAtAsc(
                                wallet.getWalletId()
                        )
                        .stream()
                        .filter(entry -> holdId.equals(entry.getHoldId())
                                && entry.getType()
                                == LedgerEntryType.HOLD_RELEASE)
                        .toList();

        assertEquals(2, releaseEntries.size());

        assertTrue(
                releaseEntries.stream().anyMatch(entry ->
                        entry.getBalanceBucket() == BalanceBucket.AVAILABLE
                                && entry.getAmount()
                                .compareTo(new BigDecimal("30.00")) == 0
                )
        );

        assertTrue(
                releaseEntries.stream().anyMatch(entry ->
                        entry.getBalanceBucket() == BalanceBucket.HELD
                                && entry.getAmount()
                                .compareTo(new BigDecimal("-30.00")) == 0
                )
        );
    }

    @Test
    void release_shouldRejectAnAlreadyReleasedHold() {

        createLedgerEntry(
                new BigDecimal("100.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        entityManager.flush();

        UUID holdId = walletService.hold(
                wallet.getWalletId(),
                new BigDecimal("30.00"),
                UUID.randomUUID()
        );

        entityManager.flush();

        walletService.release(holdId);

        entityManager.flush();

        assertThrows(
                IllegalStateException.class,
                () -> walletService.release(holdId)
        );

        entityManager.flush();

        // The second release must not return the money twice.
        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        assertEquals(
                0,
                new BigDecimal("100.00")
                        .compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(balances.heldBalance())
        );
    }

    @Test
    void release_shouldRejectUnknownHold() {

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.release(UUID.randomUUID())
        );
    }


    @Test
    void getBalances_shouldCalculateBalancesFromLedgerEntries() {

        createLedgerEntry(
                new BigDecimal("100.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        // holdId is null on purpose: ledger_entry.hold_id has a foreign key
        // to the hold table, so a random UUID would violate it.
        createLedgerEntry(
                new BigDecimal("25.00"),
                BalanceBucket.HELD,
                LedgerEntryType.HOLD,
                null
        );

        entityManager.flush();
        entityManager.clear();

        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        assertEquals(
                0,
                new BigDecimal("100.00")
                        .compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                new BigDecimal("25.00")
                        .compareTo(balances.heldBalance())
        );

        assertEquals("EGP", balances.currency());
    }

    @Test
    void hold_shouldMoveAmountFromAvailableToHeld() {

        createLedgerEntry(
                new BigDecimal("100.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        // flush only (no clear) on purpose: hold() must read the balance
        // from the database, not from a stale in-memory wallet.
        entityManager.flush();

        UUID paymentId = UUID.randomUUID();

        UUID holdId = walletService.hold(
                wallet.getWalletId(),
                new BigDecimal("30.00"),
                paymentId
        );

        entityManager.flush();
        entityManager.clear();

        Hold hold = holdRepository.findById(holdId)
                .orElseThrow();

        assertEquals(HoldStatus.ACTIVE, hold.getStatus());
        assertEquals(paymentId, hold.getPaymentId());
        assertEquals(wallet.getWalletId(), hold.getWallet().getWalletId());
        assertEquals(
                0,
                new BigDecimal("30.00").compareTo(hold.getAmount())
        );

        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        assertEquals(
                0,
                new BigDecimal("70.00")
                        .compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                new BigDecimal("30.00")
                        .compareTo(balances.heldBalance())
        );

        List<LedgerEntry> entries =
                ledgerEntryRepository
                        .findByWallet_WalletIdOrderByCreatedAtAsc(
                                wallet.getWalletId()
                        );

        List<LedgerEntry> holdEntries = entries.stream()
                .filter(entry -> holdId.equals(entry.getHoldId()))
                .toList();

        assertEquals(2, holdEntries.size());

        assertTrue(
                holdEntries.stream().anyMatch(entry ->
                        entry.getBalanceBucket() == BalanceBucket.AVAILABLE
                                && entry.getAmount()
                                .compareTo(new BigDecimal("-30.00")) == 0
                )
        );

        assertTrue(
                holdEntries.stream().anyMatch(entry ->
                        entry.getBalanceBucket() == BalanceBucket.HELD
                                && entry.getAmount()
                                .compareTo(new BigDecimal("30.00")) == 0
                )
        );
    }

    @Test
    void hold_shouldAllowHoldingTheWholeAvailableBalance() {

        createLedgerEntry(
                new BigDecimal("30.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        entityManager.flush();

        walletService.hold(
                wallet.getWalletId(),
                new BigDecimal("30.00"),
                UUID.randomUUID()
        );

        entityManager.flush();
        entityManager.clear();

        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                new BigDecimal("30.00")
                        .compareTo(balances.heldBalance())
        );
    }

    @Test
    void hold_shouldRejectWhenAvailableBalanceIsInsufficient() {

        createLedgerEntry(
                new BigDecimal("20.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        entityManager.flush();

        UUID paymentId = UUID.randomUUID();

        assertThrows(
                InsufficientFundsException.class,
                () -> walletService.hold(
                        wallet.getWalletId(),
                        new BigDecimal("50.00"),
                        paymentId
                )
        );

        entityManager.flush();

        assertTrue(
                holdRepository.findByPaymentId(paymentId).isEmpty()
        );

        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        assertEquals(
                0,
                new BigDecimal("20.00")
                        .compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(balances.heldBalance())
        );
    }

    @Test
    void hold_shouldRejectNonPositiveAmount() {

        createLedgerEntry(
                new BigDecimal("100.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        entityManager.flush();

        UUID paymentId = UUID.randomUUID();

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.hold(
                        wallet.getWalletId(),
                        BigDecimal.ZERO,
                        paymentId
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.hold(
                        wallet.getWalletId(),
                        new BigDecimal("-5.00"),
                        paymentId
                )
        );

        entityManager.flush();

        assertTrue(
                holdRepository.findByPaymentId(paymentId).isEmpty()
        );

        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        assertEquals(
                0,
                new BigDecimal("100.00")
                        .compareTo(balances.availableBalance())
        );
    }

    @Test
    void capture_shouldRemoveHeldAmountWithoutReturningIt() {

        createLedgerEntry(
                new BigDecimal("100.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        entityManager.flush();

        UUID holdId = walletService.hold(
                wallet.getWalletId(),
                new BigDecimal("30.00"),
                UUID.randomUUID()
        );

        entityManager.flush();

        walletService.capture(holdId);

        entityManager.flush();
        entityManager.clear();

        Hold hold = holdRepository.findById(holdId).orElseThrow();

        assertEquals(HoldStatus.CAPTURED, hold.getStatus());
        assertNotNull(hold.getResolvedAt());

        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        // The 30.00 is spent: it does not come back to AVAILABLE.
        assertEquals(
                0,
                new BigDecimal("70.00")
                        .compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(balances.heldBalance())
        );

        List<LedgerEntry> captureEntries =
                ledgerEntryRepository
                        .findByWallet_WalletIdOrderByCreatedAtAsc(
                                wallet.getWalletId()
                        )
                        .stream()
                        .filter(entry -> holdId.equals(entry.getHoldId())
                                && entry.getType()
                                == LedgerEntryType.PAYMENT)
                        .toList();

        assertEquals(1, captureEntries.size());

        LedgerEntry captureEntry = captureEntries.get(0);

        assertEquals(
                BalanceBucket.HELD,
                captureEntry.getBalanceBucket()
        );

        assertEquals(
                0,
                new BigDecimal("-30.00")
                        .compareTo(captureEntry.getAmount())
        );
    }

    @Test
    void capture_shouldRejectAnAlreadyCapturedHold() {

        createLedgerEntry(
                new BigDecimal("100.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        entityManager.flush();

        UUID holdId = walletService.hold(
                wallet.getWalletId(),
                new BigDecimal("30.00"),
                UUID.randomUUID()
        );

        entityManager.flush();

        walletService.capture(holdId);

        entityManager.flush();

        assertThrows(
                IllegalStateException.class,
                () -> walletService.capture(holdId)
        );

        entityManager.flush();

        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        assertEquals(
                0,
                new BigDecimal("70.00")
                        .compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(balances.heldBalance())
        );
    }

    @Test
    void capture_shouldRejectAReleasedHold() {

        createLedgerEntry(
                new BigDecimal("100.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        entityManager.flush();

        UUID holdId = walletService.hold(
                wallet.getWalletId(),
                new BigDecimal("30.00"),
                UUID.randomUUID()
        );

        entityManager.flush();

        walletService.release(holdId);

        entityManager.flush();

        assertThrows(
                IllegalStateException.class,
                () -> walletService.capture(holdId)
        );

        entityManager.flush();

        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        assertEquals(
                0,
                new BigDecimal("100.00")
                        .compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(balances.heldBalance())
        );
    }

    @Test
    void release_shouldRejectACapturedHold() {

        createLedgerEntry(
                new BigDecimal("100.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        entityManager.flush();

        UUID holdId = walletService.hold(
                wallet.getWalletId(),
                new BigDecimal("30.00"),
                UUID.randomUUID()
        );

        entityManager.flush();

        walletService.capture(holdId);

        entityManager.flush();

        assertThrows(
                IllegalStateException.class,
                () -> walletService.release(holdId)
        );

        entityManager.flush();

        // A captured payment must never be refunded by a release.
        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        assertEquals(
                0,
                new BigDecimal("70.00")
                        .compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(balances.heldBalance())
        );
    }

    @Test
    void capture_shouldRejectUnknownHold() {

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.capture(UUID.randomUUID())
        );
    }

    @Test
    void hold_shouldRejectDuplicatePaymentId() {

        createLedgerEntry(
                new BigDecimal("200.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        entityManager.flush();

        UUID paymentId = UUID.randomUUID();

        walletService.hold(
                wallet.getWalletId(),
                new BigDecimal("30.00"),
                paymentId
        );

        entityManager.flush();

        assertThrows(
                DuplicateHoldException.class,
                () -> walletService.hold(
                        wallet.getWalletId(),
                        new BigDecimal("30.00"),
                        paymentId
                )
        );

        entityManager.flush();

        // Only the first hold was applied: 200 - 30 = 170 available.
        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        assertEquals(
                0,
                new BigDecimal("170.00")
                        .compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                new BigDecimal("30.00")
                        .compareTo(balances.heldBalance())
        );
    }

    private void createLedgerEntry(
            BigDecimal amount,
            BalanceBucket bucket,
            LedgerEntryType type,
            UUID holdId
    ) {
        LedgerEntry entry = new LedgerEntry(
                UUID.randomUUID(),
                amount,
                bucket,
                type,
                null,
                holdId,
                null,
                "SYSTEM",
                "Wallet service integration test",
                null,
                LocalDateTime.now()
        );

        entry.assignWallet(wallet);

        ledgerEntryRepository.save(entry);
    }
}
