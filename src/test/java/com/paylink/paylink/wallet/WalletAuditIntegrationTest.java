package com.paylink.paylink.wallet;

import com.paylink.paylink.account.AccountHolder;
import com.paylink.paylink.account.HolderType;
import com.paylink.paylink.audit.AuditActorType;
import com.paylink.paylink.audit.AuditLog;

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
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * US-05 AC-05 (a rejected adjustment is audited) and NFR-05
 * (no ledger entry exists without an audit record).
 */
@SpringBootTest
class WalletAdjustmentAuditIntegrationTest {

    private static final String STAFF = "staff-1";

    @Autowired
    private WalletService walletService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    private UUID accountHolderId;
    private UUID walletId;
    private UUID initialEntryId;

    // Entity ids of rejected-attempt audit rows (they have no ledger entry).
    private final List<String> rejectedEntityIds = new ArrayList<>();

    @BeforeEach
    void setUp() {

        transactionTemplate =
                new TransactionTemplate(transactionManager);

        accountHolderId = UUID.randomUUID();
        walletId = UUID.randomUUID();
        initialEntryId = UUID.randomUUID();

        transactionTemplate.executeWithoutResult(status -> {

            AccountHolder holder = new AccountHolder(
                    accountHolderId,
                    HolderType.CUSTOMER,
                    "Adjustment Audit Customer",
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
                    "adjust-" + accountHolderId + "@example.com",
                    "test-password-hash"
            );

            Wallet wallet = new Wallet(walletId, accountHolderId, "EGP");
            entityManager.persist(wallet);

            LedgerEntry initialEntry = new LedgerEntry(
                    initialEntryId,
                    new BigDecimal("100.00"),
                    BalanceBucket.AVAILABLE,
                    LedgerEntryType.TOP_UP,
                    null,
                    null,
                    null,
                    "SYSTEM",
                    "Initial balance for adjustment audit tests",
                    null,
                    LocalDateTime.now()
            );

            initialEntry.assignWallet(wallet);
            entityManager.persist(initialEntry);

            entityManager.persist(new AuditLog(
                    UUID.randomUUID(),
                    AuditActorType.SYSTEM,
                    "SYSTEM",
                    "WALLET_INITIAL_BALANCE_CREATED",
                    "LEDGER_ENTRY",
                    initialEntryId.toString(),
                    initialEntry,
                    "Initial balance for adjustment audit tests",
                    Map.of("walletId", walletId.toString())
            ));
        });
    }

    @AfterEach
    void cleanUp() {

        jdbcTemplate.update(
                """
                DELETE FROM audit_log
                WHERE ledger_entry_id IN (
                    SELECT id FROM ledger_entry WHERE wallet_id = ?
                )
                """,
                walletId
        );

        for (String entityId : rejectedEntityIds) {
            jdbcTemplate.update(
                    """
                    DELETE FROM audit_log
                    WHERE entity_type = 'LEDGER_ENTRY'
                      AND entity_id = ?
                    """,
                    entityId
            );
        }

        rejectedEntityIds.clear();

        jdbcTemplate.update(
                "DELETE FROM ledger_entry WHERE wallet_id = ?", walletId);
        jdbcTemplate.update(
                "DELETE FROM hold WHERE wallet_id = ?", walletId);
        jdbcTemplate.update(
                "DELETE FROM topup WHERE wallet_id = ?", walletId);
        jdbcTemplate.update(
                "DELETE FROM wallet WHERE id = ?", walletId);
        jdbcTemplate.update(
                "DELETE FROM customer WHERE account_holder_id = ?",
                accountHolderId);
        jdbcTemplate.update(
                "DELETE FROM account_holder WHERE id = ?",
                accountHolderId);
    }

    // ---------------------------------------------------------------
    // AC-05: rejected adjustments are audited
    // ---------------------------------------------------------------

    @Test
    void adjust_wouldMakeBalanceNegative_shouldBeRejectedAndAudited() {

        rejectedEntityIds.add(initialEntryId.toString());

        assertThrows(
                InsufficientFundsException.class,
                () -> walletService.adjust(
                        initialEntryId,
                        new BigDecimal("-150.00"),
                        "Over-correction",
                        STAFF
                )
        );

        // The adjustment itself was rolled back.
        assertEquals(1, ledgerEntryCount());
        assertAvailable("100.00");

        Map<String, Object> audit = singleRejectedAudit(initialEntryId);

        assertEquals("STAFF", audit.get("actor_type").toString());
        assertEquals(STAFF, audit.get("actor_id"));
        assertEquals("LEDGER_ENTRY", audit.get("entity_type"));
        assertNull(audit.get("ledger_entry_id"));
        assertTrue(audit.get("reason").toString()
                .startsWith("Adjustment rejected:"));
    }

    @Test
    void adjust_unknownEntry_shouldBeRejectedAndAudited() {

        UUID unknownEntryId = UUID.randomUUID();
        rejectedEntityIds.add(unknownEntryId.toString());

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.adjust(
                        unknownEntryId,
                        new BigDecimal("-5.00"),
                        "Entry does not exist",
                        STAFF
                )
        );

        Map<String, Object> audit = singleRejectedAudit(unknownEntryId);

        assertEquals("STAFF", audit.get("actor_type").toString());
        assertEquals(STAFF, audit.get("actor_id"));
        assertAvailable("100.00");
    }

    @Test
    void adjust_blankActor_shouldStillBeAuditedAsUnknown() {

        rejectedEntityIds.add(initialEntryId.toString());

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.adjust(
                        initialEntryId,
                        new BigDecimal("-5.00"),
                        "No actor given",
                        " "
                )
        );

        Map<String, Object> audit = singleRejectedAudit(initialEntryId);

        assertEquals("UNKNOWN", audit.get("actor_id"));
        assertEquals(1, ledgerEntryCount());
    }

    @Test
    void adjust_valid_shouldBeAuditedAsStaff() {

        walletService.adjust(
                initialEntryId,
                new BigDecimal("-20.00"),
                "Fee correction",
                STAFF
        );

        assertAvailable("80.00");

        Map<String, Object> audit = jdbcTemplate.queryForMap(
                """
                SELECT a.actor_type, a.actor_id, a.action
                FROM audit_log a
                JOIN ledger_entry e ON a.ledger_entry_id = e.id
                WHERE e.wallet_id = ?
                  AND e.entry_type = 'ADJUSTMENT'
                """,
                walletId
        );

        assertEquals("STAFF", audit.get("actor_type").toString());
        assertEquals(STAFF, audit.get("actor_id"));
        assertEquals("WALLET_ADJUSTMENT_APPLIED", audit.get("action"));
    }

    // ---------------------------------------------------------------
    // NFR-05: no ledger entry without an audit record
    // ---------------------------------------------------------------

    @Test
    void everyKindOfLedgerEntry_shouldHaveAnAuditRecord() {

        UUID capturedHold = walletService.hold(
                walletId, new BigDecimal("30.00"), UUID.randomUUID());
        walletService.capture(capturedHold);

        UUID releasedHold = walletService.hold(
                walletId, new BigDecimal("10.00"), UUID.randomUUID());
        walletService.release(releasedHold);

        walletService.creditCommission(
                walletId, new BigDecimal("5.00"), UUID.randomUUID());

        walletService.refund(
                walletId,
                new BigDecimal("7.00"),
                UUID.randomUUID(),
                "Approved refund"
        );

        BigDecimal topUpAmount = new BigDecimal("50.00");

        walletService.credit(
                walletId,
                topUpAmount,
                "Successful top-up",
                createSuccessfulTopUp(topUpAmount)
        );

        walletService.adjust(
                initialEntryId,
                new BigDecimal("-3.00"),
                "Small correction",
                STAFF
        );

        // 1 initial + 2 hold + 1 capture + 2 hold + 2 release
        // + commission + refund + top-up + adjustment
        assertEquals(12, ledgerEntryCount());

        assertEquals(
                0,
                jdbcTemplate.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM ledger_entry e
                        LEFT JOIN audit_log a
                          ON a.ledger_entry_id = e.id
                        WHERE e.wallet_id = ?
                          AND a.id IS NULL
                        """,
                        Integer.class,
                        walletId
                ),
                "Every ledger entry must have an audit record"
        );

        assertAvailable("129.00");
    }

    // ---------------------------------------------------------------
    // helpers
    // ---------------------------------------------------------------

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

    private Map<String, Object> singleRejectedAudit(UUID entryId) {

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT actor_type, actor_id, entity_type,
                       ledger_entry_id, reason
                FROM audit_log
                WHERE action = 'WALLET_ADJUSTMENT_REJECTED'
                  AND entity_type = 'LEDGER_ENTRY'
                  AND entity_id = ?
                """,
                entryId.toString()
        );

        assertEquals(1, rows.size());

        return rows.get(0);
    }

    private int ledgerEntryCount() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM ledger_entry WHERE wallet_id = ?",
                Integer.class,
                walletId
        );
    }

    private void assertAvailable(String expected) {
        assertEquals(
                0,
                new BigDecimal(expected).compareTo(
                        walletService.getBalances(walletId)
                                .availableBalance()
                )
        );
    }
}