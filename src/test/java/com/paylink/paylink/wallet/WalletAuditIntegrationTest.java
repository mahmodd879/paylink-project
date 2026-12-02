
package com.paylink.paylink.wallet;

import com.paylink.paylink.account.AccountHolder;
import com.paylink.paylink.account.HolderType;
import com.paylink.paylink.audit.AuditLog;
import com.paylink.paylink.audit.AuditLogRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
class WalletAuditIntegrationTest {

    @Autowired
    private WalletService walletService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoSpyBean
    private AuditLogRepository auditLogRepository;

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
                    "Audit Test Customer",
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
                    "audit-" + accountHolderId + "@example.com",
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
                    "Initial audit integration test balance",
                    null,
                    LocalDateTime.now()
            );

            initialEntry.assignWallet(wallet);
            entityManager.persist(initialEntry);

            AuditLog initialAudit = new AuditLog(
                    UUID.randomUUID(),
                    com.paylink.paylink.audit.AuditActorType.SYSTEM,
                    "SYSTEM",
                    "WALLET_INITIAL_BALANCE_CREATED",
                    "LEDGER_ENTRY",
                    initialEntry.getEntryId().toString(),
                    initialEntry,
                    "Initial audit integration test balance",
                    Map.of(
                            "walletId", walletId.toString(),
                            "ledgerEntryType", "TOP_UP",
                            "balanceBucket", "AVAILABLE",
                            "amount", "100.00"
                    )
            );

            entityManager.persist(initialAudit);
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
    void hold_shouldCreateAuditForEveryLedgerMovement() {

        UUID paymentId = UUID.randomUUID();

        UUID holdId = walletService.hold(
                walletId,
                new BigDecimal("30.00"),
                paymentId
        );

        List<Map<String, Object>> audits =
                jdbcTemplate.queryForList(
                        """
                        SELECT
                            a.actor_type,
                            a.actor_id,
                            a.action,
                            a.entity_type,
                            a.entity_id,
                            a.reason,
                            a.details,
                            a.ledger_entry_id
                        FROM audit_log a
                        JOIN ledger_entry e
                          ON a.ledger_entry_id = e.id
                        WHERE e.wallet_id = ?
                          AND e.hold_id = ?
                          AND e.entry_type = 'HOLD'
                        """,
                        walletId,
                        holdId
                );

        assertEquals(2, audits.size());

        for (Map<String, Object> audit : audits) {

            assertEquals("SYSTEM", audit.get("actor_type").toString());
            assertEquals("SYSTEM", audit.get("actor_id"));
            assertEquals("WALLET_HOLD_CREATED", audit.get("action"));
            assertEquals("LEDGER_ENTRY", audit.get("entity_type"));

            assertNotNull(audit.get("entity_id"));
            assertNotNull(audit.get("ledger_entry_id"));
            assertNotNull(audit.get("reason"));
            assertNotNull(audit.get("details"));

            assertEquals(
                    audit.get("ledger_entry_id").toString(),
                    audit.get("entity_id").toString()
            );
        }

        assertEquals(
                0,
                new BigDecimal("70.00")
                        .compareTo(
                                walletService.getBalances(walletId)
                                        .availableBalance()
                        )
        );

        assertLedgerEntriesHaveAudit("HOLD");
    }

    @Test
    void release_shouldCreateAuditForEveryLedgerMovement() {

        UUID holdId = walletService.hold(
                walletId,
                new BigDecimal("30.00"),
                UUID.randomUUID()
        );

        walletService.release(holdId);

        assertEquals(
                2,
                countAuditsForEntryType("HOLD_RELEASE")
        );

        assertEquals(
                0,
                new BigDecimal("100.00")
                        .compareTo(
                                walletService.getBalances(walletId)
                                        .availableBalance()
                        )
        );

        assertLedgerEntriesHaveAudit("HOLD_RELEASE");
    }

    @Test
    void capture_shouldCreateAuditForCapturedLedgerMovement() {

        UUID holdId = walletService.hold(
                walletId,
                new BigDecimal("30.00"),
                UUID.randomUUID()
        );

        walletService.capture(holdId);

        assertEquals(
                1,
                countAuditsForEntryType("PAYMENT")
        );

        assertEquals(
                0,
                new BigDecimal("70.00")
                        .compareTo(
                                walletService.getBalances(walletId)
                                        .availableBalance()
                        )
        );

        assertLedgerEntriesHaveAudit("PAYMENT");
    }

    @Test
    void credit_shouldCreateAuditForTopUpLedgerMovement() {

        BigDecimal amount = new BigDecimal("50.00");

        UUID topUpId = createSuccessfulTopUp(amount);

        walletService.credit(
                walletId,
                amount,
                "Successful top-up",
                topUpId
        );

        assertEquals(
                2,
                countAuditsForEntryType("TOP_UP")
        );

        assertEquals(
                0,
                new BigDecimal("150.00")
                        .compareTo(
                                walletService.getBalances(walletId)
                                        .availableBalance()
                        )
        );

        assertLedgerEntriesHaveAudit("TOP_UP");
    }

    @Test
    void hold_shouldRollbackWhenAuditPersistenceFails() {

        UUID paymentId = UUID.randomUUID();

        doThrow(new IllegalStateException("Simulated audit failure"))
                .when(auditLogRepository)
                .saveAndFlush(any(AuditLog.class));

        assertThrows(
                IllegalStateException.class,
                () -> transactionTemplate.executeWithoutResult(status ->
                        walletService.hold(
                                walletId,
                                new BigDecimal("30.00"),
                                paymentId
                        )
                )
        );

        // The entire transaction must have rolled back.
        assertEquals(
                0,
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM hold WHERE payment_id = ?",
                        Integer.class,
                        paymentId
                )
        );

        assertEquals(
                1,
                jdbcTemplate.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM ledger_entry
                        WHERE wallet_id = ?
                        """,
                        Integer.class,
                        walletId
                )
        );

        WalletBalances balances = walletService.getBalances(walletId);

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

    private int countAuditsForEntryType(String entryType) {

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

    private void assertLedgerEntriesHaveAudit(String entryType) {

        int missingAuditCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM ledger_entry e
                LEFT JOIN audit_log a
                  ON a.ledger_entry_id = e.id
                WHERE e.wallet_id = ?
                  AND e.entry_type = ?
                  AND a.id IS NULL
                """,
                Integer.class,
                walletId,
                entryType
        );

        assertEquals(
                0,
                missingAuditCount,
                "Every " + entryType + " ledger entry must have an audit"
        );
    }
}