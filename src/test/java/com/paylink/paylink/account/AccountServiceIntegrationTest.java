package com.paylink.paylink.account;

import com.paylink.paylink.wallet.WalletBalances;
import com.paylink.paylink.wallet.WalletRepository;
import com.paylink.paylink.wallet.WalletService;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class AccountServiceIntegrationTest {

    @Autowired
    private AccountService accountService;

    @Autowired
    private WalletService walletService;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private StaffUserRepository staffUserRepository;

    @Autowired
    private StaffPermissionRepository staffPermissionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private UUID authorizedStaffId;
    private UUID unauthorizedStaffId;

    @BeforeEach
    void setUp() {

        StaffUser authorized = staffUserRepository.saveAndFlush(
                new StaffUser(
                        UUID.randomUUID(),
                        "auth-" + shortId(),
                        "test-hash",
                        StaffRole.SUPPORT
                )
        );

        staffPermissionRepository.saveAndFlush(
                new StaffPermission(
                        authorized,
                        Permissions.VERIFICATION_APPROVE
                )
        );

        staffPermissionRepository.saveAndFlush(
                new StaffPermission(
                        authorized,
                        Permissions.ACCOUNT_BLOCK
                )
        );

        StaffUser unauthorized = staffUserRepository.saveAndFlush(
                new StaffUser(
                        UUID.randomUUID(),
                        "noauth-" + shortId(),
                        "test-hash",
                        StaffRole.SUPPORT
                )
        );

        authorizedStaffId = authorized.getStaffUserId();
        unauthorizedStaffId = unauthorized.getStaffUserId();
    }

    @Test
    void registerCustomer_shouldCreateBasicCustomerWithEmptyWallet() {

        UUID customerId = registerCustomer();

        entityManager.flush();
        entityManager.clear();

        assertEquals(
                VerificationLevel.BASIC,
                accountService.getVerificationLevel(customerId)
        );

        UUID walletId = walletRepository
                .findByAccountHolderId(customerId)
                .orElseThrow()
                .getWalletId();

        WalletBalances balances = walletService.getBalances(walletId);

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(balances.availableBalance())
        );

        assertEquals(1, countAudit("ACCOUNT_CUSTOMER_REGISTERED", customerId));
    }

    @Test
    void registerCustomer_shouldRejectDuplicatePhone() {

        String phone = newPhone();

        accountService.registerCustomer(
                "First", phone, newEmail(), "test-hash"
        );

        entityManager.flush();

        assertThrows(
                DuplicateAccountException.class,
                () -> accountService.registerCustomer(
                        "Second", phone, newEmail(), "test-hash"
                )
        );
    }

    @Test
    void registerCustomer_shouldRejectDuplicateEmail() {

        String email = newEmail();

        accountService.registerCustomer(
                "First", newPhone(), email, "test-hash"
        );

        entityManager.flush();

        assertThrows(
                DuplicateAccountException.class,
                () -> accountService.registerCustomer(
                        "Second", newPhone(), email, "test-hash"
                )
        );
    }

    @Test
    void registerCustomer_shouldRejectInvalidEmail() {

        assertThrows(
                IllegalArgumentException.class,
                () -> accountService.registerCustomer(
                        "Bad Email", newPhone(), "not-an-email", "test-hash"
                )
        );
    }

    @Test
    void upgradeToVerified_shouldUpgradeAndAuditWhenStaffIsAuthorized() {

        UUID customerId = registerCustomer();

        accountService.upgradeToVerified(customerId, authorizedStaffId);

        entityManager.flush();
        entityManager.clear();

        assertEquals(
                VerificationLevel.VERIFIED,
                accountService.getVerificationLevel(customerId)
        );

        assertEquals(1, countAudit("ACCOUNT_VERIFIED", customerId));
    }

    @Test
    void upgradeToVerified_shouldRejectStaffWithoutPermissionAndAuditIt() {

        UUID customerId = registerCustomer();

        entityManager.flush();

        try {
            assertThrows(
                    PermissionDeniedException.class,
                    () -> accountService.upgradeToVerified(
                            customerId,
                            unauthorizedStaffId
                    )
            );

            assertEquals(
                    1,
                    countAudit("ACCOUNT_VERIFICATION_DENIED", customerId)
            );

            assertEquals(
                    VerificationLevel.BASIC,
                    accountService.getVerificationLevel(customerId)
            );

        } finally {
            // The rejected-attempt audit is committed in its own
            // transaction, so the test rollback does not remove it.
            deleteAudit(customerId);
        }
    }

    @Test
    void upgradeToVerified_shouldRejectAnAlreadyVerifiedCustomer() {

        UUID customerId = registerCustomer();

        accountService.upgradeToVerified(customerId, authorizedStaffId);

        entityManager.flush();

        assertThrows(
                IllegalStateException.class,
                () -> accountService.upgradeToVerified(
                        customerId,
                        authorizedStaffId
                )
        );
    }

    @Test
    void blockAccount_shouldBlockAndUnblockWithAudit() {

        UUID customerId = registerCustomer();

        assertFalse(accountService.isBlocked(customerId));

        accountService.blockAccount(
                customerId, authorizedStaffId, "Suspicious activity"
        );

        entityManager.flush();

        assertTrue(accountService.isBlocked(customerId));
        assertEquals(1, countAudit("ACCOUNT_BLOCKED", customerId));

        accountService.unblockAccount(
                customerId, authorizedStaffId, "Checked with customer"
        );

        entityManager.flush();

        assertFalse(accountService.isBlocked(customerId));
        assertEquals(1, countAudit("ACCOUNT_UNBLOCKED", customerId));
    }

    @Test
    void blockAccount_shouldRejectStaffWithoutPermissionAndAuditIt() {

        UUID customerId = registerCustomer();

        entityManager.flush();

        try {
            assertThrows(
                    PermissionDeniedException.class,
                    () -> accountService.blockAccount(
                            customerId,
                            unauthorizedStaffId,
                            "No permission"
                    )
            );

            assertFalse(accountService.isBlocked(customerId));

            assertEquals(
                    1,
                    countAudit("ACCOUNT_BLOCK_DENIED", customerId)
            );

        } finally {
            deleteAudit(customerId);
        }
    }

    @Test
    void blockAccount_shouldRejectAnAlreadyBlockedAccount() {

        UUID customerId = registerCustomer();

        accountService.blockAccount(
                customerId, authorizedStaffId, "First block"
        );

        entityManager.flush();

        assertThrows(
                IllegalStateException.class,
                () -> accountService.blockAccount(
                        customerId, authorizedStaffId, "Second block"
                )
        );
    }

    @Test
    void unblockAccount_shouldRejectAnActiveAccount() {

        UUID customerId = registerCustomer();

        assertThrows(
                IllegalStateException.class,
                () -> accountService.unblockAccount(
                        customerId, authorizedStaffId, "Not blocked"
                )
        );
    }

    private UUID registerCustomer() {
        return accountService.registerCustomer(
                "Test Customer",
                newPhone(),
                newEmail(),
                "test-hash"
        );
    }

    private String newPhone() {
        return "010" + shortId();
    }

    private String newEmail() {
        return "acc-" + UUID.randomUUID() + "@example.com";
    }

    private String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private int countAudit(String action, UUID entityId) {
        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM audit_log
                WHERE action = ? AND entity_id = ?
                """,
                Integer.class,
                action,
                entityId.toString()
        );
    }

    private void deleteAudit(UUID entityId) {
        jdbcTemplate.update(
                "DELETE FROM audit_log WHERE entity_id = ?",
                entityId.toString()
        );
    }
}
