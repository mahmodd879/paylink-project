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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Hard case #4: several payments hit the same wallet at the same moment
 * and the balance covers only some of them.
 *
 * This class is deliberately NOT @Transactional: every thread needs its
 * own real transaction, and the test data must be committed so that the
 * threads can see it.
 */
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

    private UUID accountHolderId;
    private UUID walletId;

    @BeforeEach
    void setUp() {
        accountHolderId = UUID.randomUUID();
        walletId = UUID.randomUUID();

        new TransactionTemplate(transactionManager).executeWithoutResult(
                status -> {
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

                    Wallet wallet = new Wallet(
                            walletId,
                            accountHolderId,
                            "EGP"
                    );
                    entityManager.persist(wallet);

                    LedgerEntry topUp = new LedgerEntry(
                            UUID.randomUUID(),
                            new BigDecimal("100.00"),
                            BalanceBucket.AVAILABLE,
                            LedgerEntryType.TOP_UP,
                            null,
                            null,
                            null,
                            "SYSTEM",
                            "Concurrency test top-up",
                            null,
                            LocalDateTime.now()
                    );
                    topUp.assignWallet(wallet);
                    entityManager.persist(topUp);
                }
        );
    }

    @AfterEach
    void cleanUp() {
        // Children first because of the foreign keys.
        jdbcTemplate.update(
                "delete from ledger_entry where wallet_id = ?", walletId
        );
        jdbcTemplate.update(
                "delete from hold where wallet_id = ?", walletId
        );
        jdbcTemplate.update(
                "delete from wallet where id = ?", walletId
        );
        jdbcTemplate.update(
                "delete from account_holder where id = ?", accountHolderId
        );
    }

    @Test
    void concurrentHolds_shouldNeverSpendMoreThanTheAvailableBalance()
            throws Exception {

        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<Boolean>> results = new ArrayList<>();

        try {
            // 10 payments of 30.00 against a balance of 100.00:
            // exactly 3 can succeed (90.00), the other 7 must be rejected.
            for (int i = 0; i < THREADS; i++) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        walletService.hold(
                                walletId,
                                new BigDecimal("30.00"),
                                UUID.randomUUID()
                        );
                        return true;
                    } catch (InsufficientFundsException exception) {
                        return false;
                    }
                }));
            }

            ready.await();
            start.countDown();

            int succeeded = 0;
            for (Future<Boolean> result : results) {
                if (result.get(30, TimeUnit.SECONDS)) {
                    succeeded++;
                }
            }

            assertEquals(3, succeeded);
        } finally {
            executor.shutdown();
        }

        WalletBalances balances = walletService.getBalances(walletId);

        assertEquals(
                0,
                new BigDecimal("10.00")
                        .compareTo(balances.availableBalance())
        );

        assertEquals(
                0,
                new BigDecimal("90.00")
                        .compareTo(balances.heldBalance())
        );
    }
}