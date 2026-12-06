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
    private UUID customerId;

    @BeforeEach
    void setUp() {
        customerId = UUID.randomUUID();

        AccountHolder accountHolder = new AccountHolder(
                customerId,
                HolderType.CUSTOMER,
                "Test Customer",
                "010" + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 8)
        );

        entityManager.persist(accountHolder);
        entityManager.flush();

        // Create the Customer row required by the top-up foreign key.
        entityManager.createNativeQuery("""
            INSERT INTO customer (
                account_holder_id,
                email,
                password_hash,
                verification_level
            )
            VALUES (
                :customerId,
                :email,
                :passwordHash,
                'BASIC'
            )
            """)
                .setParameter("customerId", customerId)
                .setParameter("email", "test-" + customerId + "@example.com")
                .setParameter("passwordHash", "test-password-hash")
                .executeUpdate();

        wallet = new Wallet(
                UUID.randomUUID(),
                customerId,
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


    @Test
    void credit_shouldIncreaseAvailableBalanceAndPersistCorrectLedgerEntry() {

        BigDecimal amount = new BigDecimal("50.00");
        String reason = "Successful card top-up";

        UUID topUpId = createTopUp(amount, TopUpStatus.SUCCESSFUL);

        walletService.credit(
                wallet.getWalletId(),
                amount,
                reason,
                topUpId
        );

        entityManager.flush();
        entityManager.clear();

        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        assertEquals(
                0,
                amount.compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(balances.heldBalance())
        );

        List<LedgerEntry> entries =
                ledgerEntryRepository
                        .findByWallet_WalletIdOrderByCreatedAtAsc(
                                wallet.getWalletId()
                        );

        List<LedgerEntry> topUpEntries = entries.stream()
                .filter(entry -> topUpId.equals(entry.getTopupId()))
                .toList();

        assertEquals(1, topUpEntries.size());

        LedgerEntry entry = topUpEntries.get(0);

        assertEquals(LedgerEntryType.TOP_UP, entry.getType());
        assertEquals(BalanceBucket.AVAILABLE, entry.getBalanceBucket());

        assertEquals(
                0,
                amount.compareTo(entry.getAmount())
        );

        assertEquals(reason, entry.getReason());
        assertEquals("SYSTEM", entry.getCreatedBy());
        assertNull(entry.getPaymentId());
        assertNull(entry.getHoldId());
        assertNull(entry.getAdjustmentOfEntryId());
    }


    @Test
    void credit_shouldLeaveHeldBalanceUnchanged() {

        createLedgerEntry(
                new BigDecimal("20.00"),
                BalanceBucket.HELD,
                LedgerEntryType.HOLD,
                null
        );

        BigDecimal topUpAmount = new BigDecimal("50.00");

        UUID topUpId = createTopUp(
                topUpAmount,
                TopUpStatus.SUCCESSFUL
        );

        entityManager.flush();

        walletService.credit(
                wallet.getWalletId(),
                topUpAmount,
                "Top-up test",
                topUpId
        );

        entityManager.flush();
        entityManager.clear();

        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        assertEquals(
                0,
                new BigDecimal("50.00")
                        .compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                new BigDecimal("20.00")
                        .compareTo(balances.heldBalance())
        );
    }


    @Test
    void credit_shouldRejectNullAmount() {

        UUID topUpId = createTopUp(
                new BigDecimal("50.00"),
                TopUpStatus.SUCCESSFUL
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.credit(
                        wallet.getWalletId(),
                        null,
                        "Test top-up",
                        topUpId
                )
        );

        assertFalse(ledgerEntryRepository.existsByTopupId(topUpId));
    }


    @Test
    void credit_shouldRejectZeroAmount() {

        UUID topUpId = createTopUp(
                new BigDecimal("50.00"),
                TopUpStatus.SUCCESSFUL
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.credit(
                        wallet.getWalletId(),
                        BigDecimal.ZERO,
                        "Test top-up",
                        topUpId
                )
        );

        assertFalse(ledgerEntryRepository.existsByTopupId(topUpId));
    }


    @Test
    void credit_shouldRejectNegativeAmount() {

        UUID topUpId = createTopUp(
                new BigDecimal("50.00"),
                TopUpStatus.SUCCESSFUL
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.credit(
                        wallet.getWalletId(),
                        new BigDecimal("-10.00"),
                        "Test top-up",
                        topUpId
                )
        );

        assertFalse(ledgerEntryRepository.existsByTopupId(topUpId));
    }


    @Test
    void credit_shouldRejectAmountWithMoreThanTwoDecimalPlaces() {

        UUID topUpId = createTopUp(
                new BigDecimal("50.00"),
                TopUpStatus.SUCCESSFUL
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.credit(
                        wallet.getWalletId(),
                        new BigDecimal("10.001"),
                        "Test top-up",
                        topUpId
                )
        );

        assertFalse(ledgerEntryRepository.existsByTopupId(topUpId));
    }


    @Test
    void credit_shouldRejectAmountBeyondNumericPrecision() {

        UUID topUpId = createTopUp(
                new BigDecimal("50.00"),
                TopUpStatus.SUCCESSFUL
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.credit(
                        wallet.getWalletId(),
                        new BigDecimal("100000000000000000.00"),
                        "Test top-up",
                        topUpId
                )
        );

        assertFalse(ledgerEntryRepository.existsByTopupId(topUpId));
    }


    @Test
    void credit_shouldRejectNullReason() {

        BigDecimal amount = new BigDecimal("50.00");

        UUID topUpId = createTopUp(
                amount,
                TopUpStatus.SUCCESSFUL
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.credit(
                        wallet.getWalletId(),
                        amount,
                        null,
                        topUpId
                )
        );

        assertFalse(ledgerEntryRepository.existsByTopupId(topUpId));
    }


    @Test
    void credit_shouldRejectBlankReason() {

        BigDecimal amount = new BigDecimal("50.00");

        UUID topUpId = createTopUp(
                amount,
                TopUpStatus.SUCCESSFUL
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.credit(
                        wallet.getWalletId(),
                        amount,
                        "   ",
                        topUpId
                )
        );

        assertFalse(ledgerEntryRepository.existsByTopupId(topUpId));
    }


    @Test
    void credit_shouldRejectReasonLongerThan255Characters() {

        BigDecimal amount = new BigDecimal("50.00");

        UUID topUpId = createTopUp(
                amount,
                TopUpStatus.SUCCESSFUL
        );

        String longReason = "A".repeat(256);

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.credit(
                        wallet.getWalletId(),
                        amount,
                        longReason,
                        topUpId
                )
        );

        assertFalse(ledgerEntryRepository.existsByTopupId(topUpId));
    }


    @Test
    void credit_shouldRejectNullTopUpId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.credit(
                        wallet.getWalletId(),
                        new BigDecimal("50.00"),
                        "Test top-up",
                        null
                )
        );

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(
                        walletService.getBalances(wallet.getWalletId())
                                .availableBalance()
                )
        );
    }


    @Test
    void credit_shouldRejectUnknownWallet() {

        BigDecimal amount = new BigDecimal("50.00");

        UUID topUpId = createTopUp(
                amount,
                TopUpStatus.SUCCESSFUL
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.credit(
                        UUID.randomUUID(),
                        amount,
                        "Test top-up",
                        topUpId
                )
        );

        assertFalse(ledgerEntryRepository.existsByTopupId(topUpId));

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(
                        walletService.getBalances(wallet.getWalletId())
                                .availableBalance()
                )
        );
    }


    @Test
    void credit_shouldRejectUnknownTopUp() {

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.credit(
                        wallet.getWalletId(),
                        new BigDecimal("50.00"),
                        "Test top-up",
                        UUID.randomUUID()
                )
        );

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(
                        walletService.getBalances(wallet.getWalletId())
                                .availableBalance()
                )
        );
    }


    @Test
    void credit_shouldRejectPendingTopUp() {

        BigDecimal amount = new BigDecimal("50.00");

        UUID topUpId = createTopUp(
                amount,
                TopUpStatus.PENDING
        );

        assertThrows(
                IllegalStateException.class,
                () -> walletService.credit(
                        wallet.getWalletId(),
                        amount,
                        "Pending top-up",
                        topUpId
                )
        );

        assertFalse(ledgerEntryRepository.existsByTopupId(topUpId));
    }


    @Test
    void credit_shouldRejectFailedTopUp() {

        BigDecimal amount = new BigDecimal("50.00");

        UUID topUpId = createTopUp(
                amount,
                TopUpStatus.FAILED
        );

        assertThrows(
                IllegalStateException.class,
                () -> walletService.credit(
                        wallet.getWalletId(),
                        amount,
                        "Failed top-up",
                        topUpId
                )
        );

        assertFalse(ledgerEntryRepository.existsByTopupId(topUpId));
    }

    @Test
    void credit_shouldRejectTopUpOwnedByDifferentWallet() {

        BigDecimal amount = new BigDecimal("50.00");

        UUID topUpId = createTopUp(
                amount,
                TopUpStatus.SUCCESSFUL
        );

        UUID otherAccountHolderId = UUID.randomUUID();

        AccountHolder otherHolder = new AccountHolder(
                otherAccountHolderId,
                HolderType.CUSTOMER,
                "Other Test Customer",
                "011" + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 8)
        );

        entityManager.persist(otherHolder);

        Wallet otherWallet = new Wallet(
                UUID.randomUUID(),
                otherAccountHolderId,
                "EGP"
        );

        walletRepository.saveAndFlush(otherWallet);

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.credit(
                        otherWallet.getWalletId(),
                        amount,
                        "Wrong wallet",
                        topUpId
                )
        );

        assertFalse(ledgerEntryRepository.existsByTopupId(topUpId));

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(
                        walletService.getBalances(wallet.getWalletId())
                                .availableBalance()
                )
        );

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(
                        walletService.getBalances(otherWallet.getWalletId())
                                .availableBalance()
                )
        );
    }


    @Test
    void credit_shouldRejectAmountDifferentFromTopUpAmount() {

        UUID topUpId = createTopUp(
                new BigDecimal("100.00"),
                TopUpStatus.SUCCESSFUL
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.credit(
                        wallet.getWalletId(),
                        new BigDecimal("50.00"),
                        "Incorrect amount",
                        topUpId
                )
        );

        assertFalse(ledgerEntryRepository.existsByTopupId(topUpId));
    }


    @Test
    void credit_shouldRejectDuplicateTopUpCredit() {

        BigDecimal amount = new BigDecimal("50.00");

        UUID topUpId = createTopUp(
                amount,
                TopUpStatus.SUCCESSFUL
        );

        walletService.credit(
                wallet.getWalletId(),
                amount,
                "Successful top-up",
                topUpId
        );

        entityManager.flush();

        assertThrows(
                IllegalStateException.class,
                () -> walletService.credit(
                        wallet.getWalletId(),
                        amount,
                        "Duplicate top-up",
                        topUpId
                )
        );

        entityManager.flush();
        entityManager.clear();

        WalletBalances balances =
                walletService.getBalances(wallet.getWalletId());

        assertEquals(
                0,
                amount.compareTo(balances.availableBalance())
        );

        assertEquals(
                1,
                ledgerEntryRepository
                        .findByWallet_WalletIdOrderByCreatedAtAsc(
                                wallet.getWalletId()
                        )
                        .stream()
                        .filter(entry -> topUpId.equals(entry.getTopupId()))
                        .count()
        );
    }
    @Test
    void getTransactionHistory_shouldReturnAllLedgerEntriesOfTheWallet() {

        createLedgerEntry(
                new BigDecimal("100.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        createLedgerEntry(
                new BigDecimal("-30.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.HOLD,
                null
        );

        entityManager.flush();
        entityManager.clear();

        List<TransactionView> history =
                walletService.getTransactionHistory(wallet.getWalletId());

        assertEquals(2, history.size());

        assertTrue(history.stream().anyMatch(view ->
                view.type() == LedgerEntryType.TOP_UP
                        && view.amount()
                        .compareTo(new BigDecimal("100.00")) == 0
        ));

        assertTrue(history.stream().anyMatch(view ->
                view.type() == LedgerEntryType.HOLD
                        && view.amount()
                        .compareTo(new BigDecimal("-30.00")) == 0
        ));
    }

    @Test
    void getTransactionHistory_shouldRejectUnknownWallet() {

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.getTransactionHistory(UUID.randomUUID())
        );
    }
    @Test
    void creditCommission_shouldIncreaseAvailableBalance() {

        walletService.creditCommission(
                wallet.getWalletId(),
                new BigDecimal("1.00"),
                UUID.randomUUID()
        );

        entityManager.flush();
        entityManager.clear();

        assertEquals(
                0,
                new BigDecimal("1.00").compareTo(
                        walletService.getBalances(wallet.getWalletId())
                                .availableBalance()
                )
        );
    }

    @Test
    void creditCommission_shouldRejectTheSamePaymentTwice() {

        UUID paymentId = UUID.randomUUID();

        walletService.creditCommission(
                wallet.getWalletId(),
                new BigDecimal("1.00"),
                paymentId
        );

        entityManager.flush();

        assertThrows(
                IllegalStateException.class,
                () -> walletService.creditCommission(
                        wallet.getWalletId(),
                        new BigDecimal("1.00"),
                        paymentId
                )
        );
    }

    @Test
    void refund_shouldReturnMoneyToAvailableBalance() {

        walletService.refund(
                wallet.getWalletId(),
                new BigDecimal("40.00"),
                UUID.randomUUID(),
                "Approved refund request"
        );

        entityManager.flush();
        entityManager.clear();

        assertEquals(
                0,
                new BigDecimal("40.00").compareTo(
                        walletService.getBalances(wallet.getWalletId())
                                .availableBalance()
                )
        );
    }

    @Test
    void refund_shouldRejectTheSamePaymentTwice() {

        UUID paymentId = UUID.randomUUID();

        walletService.refund(
                wallet.getWalletId(),
                new BigDecimal("40.00"),
                paymentId,
                "Approved refund request"
        );

        entityManager.flush();

        assertThrows(
                IllegalStateException.class,
                () -> walletService.refund(
                        wallet.getWalletId(),
                        new BigDecimal("40.00"),
                        paymentId,
                        "Approved refund request"
                )
        );
    }

    @Test
    void adjust_shouldCreateLinkedEntryWithoutChangingTheOriginal() {

        createLedgerEntry(
                new BigDecimal("100.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        entityManager.flush();
        entityManager.clear();

        LedgerEntry original = ledgerEntryRepository
                .findByWallet_WalletIdOrderByCreatedAtAsc(
                        wallet.getWalletId()
                )
                .get(0);

        walletService.adjust(
                original.getEntryId(),
                new BigDecimal("-30.00"),
                "Wrong amount recorded",
                "support-1"
        );

        entityManager.flush();
        entityManager.clear();

        List<LedgerEntry> entries = ledgerEntryRepository
                .findByWallet_WalletIdOrderByCreatedAtAsc(
                        wallet.getWalletId()
                );

        assertEquals(2, entries.size());

        LedgerEntry adjustment = entries.stream()
                .filter(e -> e.getType() == LedgerEntryType.ADJUSTMENT)
                .findFirst()
                .orElseThrow();

        assertEquals(
                original.getEntryId(),
                adjustment.getAdjustmentOfEntryId()
        );

        assertEquals("support-1", adjustment.getCreatedBy());

        assertEquals(
                0,
                new BigDecimal("100.00").compareTo(
                        entries.stream()
                                .filter(e -> e.getEntryId()
                                        .equals(original.getEntryId()))
                                .findFirst()
                                .orElseThrow()
                                .getAmount()
                )
        );

        assertEquals(
                0,
                new BigDecimal("70.00").compareTo(
                        walletService.getBalances(wallet.getWalletId())
                                .availableBalance()
                )
        );
    }

    @Test
    void adjust_shouldRejectCorrectionThatMakesBalanceNegative() {

        createLedgerEntry(
                new BigDecimal("100.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null
        );

        entityManager.flush();
        entityManager.clear();

        UUID originalId = ledgerEntryRepository
                .findByWallet_WalletIdOrderByCreatedAtAsc(
                        wallet.getWalletId()
                )
                .get(0)
                .getEntryId();

        assertThrows(
                InsufficientFundsException.class,
                () -> walletService.adjust(
                        originalId,
                        new BigDecimal("-150.00"),
                        "Too large correction",
                        "support-1"
                )
        );
    }

    @Test
    void adjust_shouldRejectUnknownEntry() {

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.adjust(
                        UUID.randomUUID(),
                        new BigDecimal("10.00"),
                        "Unknown entry",
                        "support-1"
                )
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

    private UUID createTopUp(
            BigDecimal amount,
            TopUpStatus status
    ) {
        UUID topUpId = UUID.randomUUID();

        TopUp topUp = new TopUp(
                topUpId,
                wallet,
                customerId,
                null,
                amount,
                TopUpMethod.SIMULATED_CARD
        );

        if (status == TopUpStatus.SUCCESSFUL) {
            topUp.markSuccessful();
        } else if (status == TopUpStatus.FAILED) {
            topUp.markFailed();
        }

        entityManager.persist(topUp);
        entityManager.flush();

        return topUpId;
    }
}
