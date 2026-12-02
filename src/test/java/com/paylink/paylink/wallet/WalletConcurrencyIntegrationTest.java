
package com.paylink.paylink.wallet;

import com.paylink.paylink.account.AccountHolder;
import com.paylink.paylink.account.HolderType;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class WalletConcurrencyIntegrationTest {

    private static final int THREADS = 10;

    @Autowired
    private WalletService walletService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private TransactionTemplate transactionTemplate;

    private UUID accountHolderId;
    private UUID walletId;

    @BeforeEach
    void setUp() {

        transactionTemplate =
                new TransactionTemplate(transactionManager);

        accountHolderId = UUID.randomUUID();
        walletId = UUID.randomUUID();

        transactionTemplate.executeWithoutResult(status -> {

            AccountHolder holder = new AccountHolder(
                    accountHolderId,
                    HolderType.CUSTOMER,
                    "Concurrency Customer",
                    "010" + UUID.randomUUID()
                            .toString()
                            .replace("-", "")
                            .substring(0, 8)
            );

            entityManager.persist(holder);
            entityManager.flush();

            jdbcTemplate.update(
                    """
                    INSERT INTO customer (
                        account_holder_id,
                        email,
                        password_hash,
                        verification_level
                    )
                    VALUES (?, ?, ?, 'BASIC')
                    """,
                    accountHolderId,
                    "concurrency-" + accountHolderId + "@example.com",
                    "test-password-hash"
            );

            Wallet wallet = new Wallet(
                    walletId,
                    accountHolderId,
                    "EGP"
            );

            entityManager.persist(wallet);

            LedgerEntry initialEntry = new LedgerEntry(
                    UUID.randomUUID(),
                    new BigDecimal("100.00"),
                    BalanceBucket.AVAILABLE,
                    LedgerEntryType.TOP_UP,
                    null,
                    null,
                    null,
                    "SYSTEM",
                    "Concurrency test initial balance",
                    null,
                    LocalDateTime.now()
            );

            initialEntry.assignWallet(wallet);
            entityManager.persist(initialEntry);
        });
    }

    @AfterEach
    void cleanUp() {

        jdbcTemplate.update(
                """
                DELETE FROM audit_log
                WHERE ledger_entry_id IN (
                    SELECT id
                    FROM ledger_entry
                    WHERE wallet_id = ?
                )
                """,
                walletId
        );

        jdbcTemplate.update(
                "DELETE FROM ledger_entry WHERE wallet_id = ?",
                walletId
        );

        jdbcTemplate.update(
                "DELETE FROM hold WHERE wallet_id = ?",
                walletId
        );

        jdbcTemplate.update(
                "DELETE FROM topup WHERE wallet_id = ?",
                walletId
        );

        jdbcTemplate.update(
                "DELETE FROM wallet WHERE id = ?",
                walletId
        );

        jdbcTemplate.update(
                "DELETE FROM customer WHERE account_holder_id = ?",
                accountHolderId
        );

        jdbcTemplate.update(
                "DELETE FROM account_holder WHERE id = ?",
                accountHolderId
        );
    }

    @Test
    void concurrentHolds_shouldNeverSpendMoreThanAvailableBalance()
            throws Exception {

        List<Attempt> results = runConcurrently(() -> {

            try {
                walletService.hold(
                        walletId,
                        new BigDecimal("30.00"),
                        UUID.randomUUID()
                );

                return Attempt.SUCCESS;

            } catch (InsufficientFundsException exception) {
                return Attempt.INSUFFICIENT_FUNDS;
            }
        });

        assertEquals(3, count(results, Attempt.SUCCESS));
        assertEquals(7, count(results, Attempt.INSUFFICIENT_FUNDS));

        assertBalances("10.00", "90.00");

        assertEquals(6, countLedgerEntries(LedgerEntryType.HOLD));
        assertEquals(6, countAuditsForType("HOLD"));
    }

    @Test
    void concurrentHolds_shouldCreateOnlyOneHoldForSamePaymentId()
            throws Exception {

        UUID paymentId = UUID.randomUUID();

        List<Attempt> results = runConcurrently(() -> {

            try {
                walletService.hold(
                        walletId,
                        new BigDecimal("30.00"),
                        paymentId
                );

                return Attempt.SUCCESS;

            } catch (DuplicateHoldException exception) {
                return Attempt.DUPLICATE;
            }
        });

        assertEquals(1, count(results, Attempt.SUCCESS));
        assertEquals(9, count(results, Attempt.DUPLICATE));

        assertBalances("70.00", "30.00");

        assertEquals(1, countHoldsForPayment(paymentId));
        assertEquals(2, countLedgerEntries(LedgerEntryType.HOLD));
        assertEquals(2, countAuditsForType("HOLD"));
    }

    @Test
    void concurrentReleases_shouldReleaseTheSameHoldOnlyOnce()
            throws Exception {

        UUID holdId = createHold();

        List<Attempt> results = runConcurrently(() -> {

            try {
                walletService.release(holdId);
                return Attempt.SUCCESS;

            } catch (IllegalStateException exception) {
                return Attempt.ALREADY_RESOLVED;
            }
        });

        assertEquals(1, count(results, Attempt.SUCCESS));

        assertEquals(
                9,
                count(results, Attempt.ALREADY_RESOLVED)
        );

        assertBalances("100.00", "0.00");

        assertEquals(
                2,
                countLedgerEntries(LedgerEntryType.HOLD_RELEASE)
        );

        assertEquals(
                2,
                countAuditsForType("HOLD_RELEASE")
        );
    }

    @Test
    void concurrentCaptures_shouldCaptureTheSameHoldOnlyOnce()
            throws Exception {

        UUID holdId = createHold();

        List<Attempt> results = runConcurrently(() -> {

            try {
                walletService.capture(holdId);
                return Attempt.SUCCESS;

            } catch (IllegalStateException exception) {
                return Attempt.ALREADY_RESOLVED;
            }
        });

        assertEquals(1, count(results, Attempt.SUCCESS));

        assertEquals(
                9,
                count(results, Attempt.ALREADY_RESOLVED)
        );

        assertBalances("70.00", "0.00");

        assertEquals(
                1,
                countLedgerEntries(LedgerEntryType.PAYMENT)
        );

        assertEquals(
                1,
                countAuditsForType("PAYMENT")
        );
    }

    @Test
    void concurrentCredits_shouldCreditSameTopUpOnlyOnce()
            throws Exception {

        BigDecimal amount = new BigDecimal("50.00");

        UUID topUpId = createSuccessfulTopUp(amount);

        List<Attempt> results = runConcurrently(() -> {

            try {
                walletService.credit(
                        walletId,
                        amount,
                        "Concurrent top-up test",
                        topUpId
                );

                return Attempt.SUCCESS;

            } catch (IllegalStateException exception) {
                return Attempt.ALREADY_RESOLVED;
            }
        });

        assertEquals(1, count(results, Attempt.SUCCESS));

        assertEquals(
                9,
                count(results, Attempt.ALREADY_RESOLVED)
        );

        assertBalances("150.00", "0.00");

        assertEquals(
                1,
                countTopUpLedgerEntries(topUpId)
        );

        assertEquals(
                1,
                countAuditsForTopUp(topUpId)
        );
    }

    private List<Attempt> runConcurrently(
            Callable<Attempt> operation
    ) throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(THREADS);

        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<Attempt>> futures = new ArrayList<>();

        try {

            for (int i = 0; i < THREADS; i++) {

                futures.add(executor.submit(() -> {

                    ready.countDown();

                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException(
                                "Workers did not start in time"
                        );
                    }

                    return operation.call();
                }));
            }

            assertTrue(
                    ready.await(10, TimeUnit.SECONDS),
                    "Not all workers became ready"
            );

            start.countDown();

            List<Attempt> results = new ArrayList<>();

            for (Future<Attempt> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }

            return results;

        } finally {

            start.countDown();
            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(10, TimeUnit.SECONDS),
                    "Concurrency test workers did not terminate"
            );
        }
    }

    private UUID createHold() {

        return walletService.hold(
                walletId,
                new BigDecimal("30.00"),
                UUID.randomUUID()
        );
    }

    private UUID createSuccessfulTopUp(BigDecimal amount) {

        UUID topUpId = UUID.randomUUID();

        transactionTemplate.executeWithoutResult(status -> {

            Wallet wallet = entityManager.find(Wallet.class, walletId);

            TopUp topUp = new TopUp(
                    topUpId,
                    wallet,
                    accountHolderId,
                    null,
                    amount,
                    TopUpMethod.SIMULATED_CARD
            );

            topUp.markSuccessful();

            entityManager.persist(topUp);
        });

        return topUpId;
    }

    private void assertBalances(
            String expectedAvailable,
            String expectedHeld
    ) {

        WalletBalances balances =
                walletService.getBalances(walletId);

        assertEquals(
                0,
                new BigDecimal(expectedAvailable)
                        .compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                new BigDecimal(expectedHeld)
                        .compareTo(balances.heldBalance())
        );
    }

    private int countLedgerEntries(LedgerEntryType type) {

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM ledger_entry
                WHERE wallet_id = ?
                  AND entry_type = ?
                """,
                Integer.class,
                walletId,
                type.name()
        );
    }

    private int countHoldsForPayment(UUID paymentId) {

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM hold
                WHERE payment_id = ?
                """,
                Integer.class,
                paymentId
        );
    }

    private int countAuditsForType(String entryType) {

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM audit_log a
                JOIN ledger_entry e
                  ON a.ledger_entry_id = e.id
                WHERE e.wallet_id = ?
                  AND e.entry_type = ?
                """,
                Integer.class,
                walletId,
                entryType
        );
    }

    private int countTopUpLedgerEntries(UUID topUpId) {

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM ledger_entry
                WHERE wallet_id = ?
                  AND topup_id = ?
                """,
                Integer.class,
                walletId,
                topUpId
        );
    }

    private int countAuditsForTopUp(UUID topUpId) {

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM audit_log a
                JOIN ledger_entry e
                  ON a.ledger_entry_id = e.id
                WHERE e.wallet_id = ?
                  AND e.topup_id = ?
                """,
                Integer.class,
                walletId,
                topUpId
        );
    }

    private int count(
            List<Attempt> results,
            Attempt expected
    ) {
        return (int) results.stream()
                .filter(result -> result == expected)
                .count();
    }

    private enum Attempt {
        SUCCESS,
        INSUFFICIENT_FUNDS,
        DUPLICATE,
        ALREADY_RESOLVED
    }
}