package com.paylink.paylink.account;

import com.paylink.paylink.audit.AuditAction;
import com.paylink.paylink.audit.AuditActorType;
import com.paylink.paylink.audit.AuditService;
import com.paylink.paylink.wallet.WalletService;

import jakarta.persistence.EntityManager;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class AccountServiceImpl implements AccountService {

    private static final String ACCOUNT_HOLDER = "ACCOUNT_HOLDER";

    private final AccountHolderRepository accountHolderRepository;
    private final CustomerRepository customerRepository;
    private final StaffPermissionRepository staffPermissionRepository;
    private final WalletService walletService;
    private final AuditService auditService;
    private final EntityManager entityManager;

    public AccountServiceImpl(
            AccountHolderRepository accountHolderRepository,
            CustomerRepository customerRepository,
            StaffPermissionRepository staffPermissionRepository,
            WalletService walletService,
            AuditService auditService,
            EntityManager entityManager
    ) {
        this.accountHolderRepository = accountHolderRepository;
        this.customerRepository = customerRepository;
        this.staffPermissionRepository = staffPermissionRepository;
        this.walletService = walletService;
        this.auditService = auditService;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public UUID registerCustomer(
            String fullName,
            String phone,
            String email,
            String passwordHash
    ) {
        if (phone != null
                && accountHolderRepository.existsByPhone(phone)) {
            throw new DuplicateAccountException(
                    "Phone number is already registered"
            );
        }

        if (email != null
                && customerRepository.existsByEmail(email.trim())) {
            throw new DuplicateAccountException(
                    "Email is already registered"
            );
        }

        // The entities validate the name, phone and email themselves.
        AccountHolder holder = accountHolderRepository.saveAndFlush(
                new AccountHolder(
                        UUID.randomUUID(),
                        HolderType.CUSTOMER,
                        fullName,
                        phone
                )
        );

        // persist (not save): the id is derived from the account holder
        // (@MapsId), and merge fails with a null identifier.
        Customer customer = new Customer(holder, email, passwordHash);

        entityManager.persist(customer);
        entityManager.flush();

        walletService.createWallet(holder.getAccountHolderId());

        UUID customerId = holder.getAccountHolderId();

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("verificationLevel", VerificationLevel.BASIC.name());

        auditService.record(
                AuditActorType.CUSTOMER,
                customerId.toString(),
                AuditAction.ACCOUNT_CUSTOMER_REGISTERED,
                ACCOUNT_HOLDER,
                customerId.toString(),
                "Customer registered",
                details
        );

        return customerId;
    }

    @Override
    @Transactional
    public void upgradeToVerified(UUID customerId, UUID staffUserId) {

        requirePermission(
                staffUserId,
                Permissions.VERIFICATION_APPROVE,
                AuditAction.ACCOUNT_VERIFICATION_DENIED,
                customerId
        );

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Customer not found: " + customerId
                ));

        VerificationLevel before = customer.getVerificationLevel();

        customer.markVerified();

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("oldLevel", before.name());
        details.put("newLevel", VerificationLevel.VERIFIED.name());

        auditService.record(
                AuditActorType.STAFF,
                staffUserId.toString(),
                AuditAction.ACCOUNT_VERIFIED,
                ACCOUNT_HOLDER,
                customerId.toString(),
                "Verification upgrade approved",
                details
        );
    }

    @Override
    @Transactional
    public void blockAccount(
            UUID accountHolderId,
            UUID staffUserId,
            String reason
    ) {
        requirePermission(
                staffUserId,
                Permissions.ACCOUNT_BLOCK,
                AuditAction.ACCOUNT_BLOCK_DENIED,
                accountHolderId
        );

        validateReason(reason);

        AccountHolder holder = findHolder(accountHolderId);

        if (holder.getStatus() == AccountStatus.BLOCKED) {
            throw new IllegalStateException("Account is already blocked");
        }

        holder.blockIndefinitely();

        auditStatusChange(
                staffUserId,
                AuditAction.ACCOUNT_BLOCKED,
                accountHolderId,
                AccountStatus.ACTIVE,
                AccountStatus.BLOCKED,
                reason
        );
    }

    @Override
    @Transactional
    public void unblockAccount(
            UUID accountHolderId,
            UUID staffUserId,
            String reason
    ) {
        requirePermission(
                staffUserId,
                Permissions.ACCOUNT_BLOCK,
                AuditAction.ACCOUNT_BLOCK_DENIED,
                accountHolderId
        );

        validateReason(reason);

        AccountHolder holder = findHolder(accountHolderId);

        if (holder.getStatus() == AccountStatus.ACTIVE) {
            throw new IllegalStateException("Account is not blocked");
        }

        holder.activate();

        auditStatusChange(
                staffUserId,
                AuditAction.ACCOUNT_UNBLOCKED,
                accountHolderId,
                AccountStatus.BLOCKED,
                AccountStatus.ACTIVE,
                reason
        );
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isBlocked(UUID accountHolderId) {

        AccountHolder holder = findHolder(accountHolderId);

        if (holder.getStatus() != AccountStatus.BLOCKED) {
            return false;
        }

        return holder.getBlockedUntil() == null
                || holder.getBlockedUntil().isAfter(LocalDateTime.now());
    }

    @Override
    @Transactional(readOnly = true)
    public VerificationLevel getVerificationLevel(UUID customerId) {

        return customerRepository.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Customer not found: " + customerId
                ))
                .getVerificationLevel();
    }

    private AccountHolder findHolder(UUID accountHolderId) {
        return accountHolderRepository.findById(accountHolderId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Account not found: " + accountHolderId
                ));
    }

    private void validateReason(String reason) {
        if (reason == null || reason.isBlank() || reason.length() > 255) {
            throw new IllegalArgumentException("Invalid reason");
        }
    }

    private void requirePermission(
            UUID staffUserId,
            String permissionCode,
            AuditAction deniedAction,
            UUID targetId
    ) {
        boolean allowed = staffUserId != null
                && staffPermissionRepository.existsById(
                new StaffPermissionId(staffUserId, permissionCode)
        );

        if (allowed) {
            return;
        }

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("requiredPermission", permissionCode);

        // Own transaction: the record must survive the rollback below.
        auditService.recordRejected(
                AuditActorType.STAFF,
                staffUserId == null ? "UNKNOWN" : staffUserId.toString(),
                deniedAction,
                ACCOUNT_HOLDER,
                String.valueOf(targetId),
                "Missing permission " + permissionCode,
                details
        );

        throw new PermissionDeniedException(
                "Missing permission " + permissionCode
        );
    }

    private void auditStatusChange(
            UUID staffUserId,
            AuditAction action,
            UUID accountHolderId,
            AccountStatus before,
            AccountStatus after,
            String reason
    ) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("oldStatus", before.name());
        details.put("newStatus", after.name());

        auditService.record(
                AuditActorType.STAFF,
                staffUserId.toString(),
                action,
                ACCOUNT_HOLDER,
                accountHolderId.toString(),
                reason,
                details
        );
    }
}