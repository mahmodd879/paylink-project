package com.paylink.paylink.wallet;

import com.paylink.paylink.audit.AuditAction;
import com.paylink.paylink.audit.AuditActorType;
import com.paylink.paylink.audit.AuditService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class WalletServiceImpl implements WalletService {

    private static final String SYSTEM_ACTOR = "SYSTEM";
    private static final String LEDGER_ENTRY = "LEDGER_ENTRY";
    private static final int MAX_ACTOR_LENGTH = 50;
    private static final int MAX_REASON_LENGTH = 255;

    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final HoldRepository holdRepository;
    private final TopUpRepository topUpRepository;
    private final AuditService auditService;

    public WalletServiceImpl(
            WalletRepository walletRepository,
            LedgerEntryRepository ledgerEntryRepository,
            HoldRepository holdRepository,
            TopUpRepository topUpRepository,
            AuditService auditService
    ) {
        this.walletRepository = walletRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.holdRepository = holdRepository;
        this.topUpRepository = topUpRepository;
        this.auditService = auditService;
    }

    @Override
    // Insufficient funds is a business answer, not a technical failure. Without
    // this, the exception would mark the caller's transaction rollback-only and
    // the rejected payment could never be saved.
    @Transactional(noRollbackFor = InsufficientFundsException.class)
    public UUID hold(
            UUID walletId,
            BigDecimal amount,
            UUID paymentId
    ) {
        validatePositiveAmount(amount);

        if (paymentId == null) {
            throw new IllegalArgumentException(
                    "Payment ID cannot be null"
            );
        }

        if (walletId == null) {
            throw new IllegalArgumentException(
                    "Wallet ID cannot be null"
            );
        }

        Wallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> walletNotFound(walletId));

        if (holdRepository.findByPaymentId(paymentId).isPresent()) {
            throw new DuplicateHoldException(
                    "A hold already exists for payment " + paymentId
            );
        }

        BigDecimal available =
                sumBucket(walletId, BalanceBucket.AVAILABLE);

        if (available.compareTo(amount) < 0) {
            throw new InsufficientFundsException(
                    "Available balance " + available
                            + " is less than " + amount
            );
        }

        Hold hold = new Hold(
                UUID.randomUUID(),
                wallet,
                paymentId,
                amount
        );

        holdRepository.save(hold);

        String reason = "Funds held for payment " + paymentId;

        saveEntry(
                wallet,
                amount.negate(),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.HOLD,
                paymentId,
                hold.getHoldId(),
                null,
                null,
                SYSTEM_ACTOR,
                reason,
                AuditAction.WALLET_HOLD_CREATED
        );

        saveEntry(
                wallet,
                amount,
                BalanceBucket.HELD,
                LedgerEntryType.HOLD,
                paymentId,
                hold.getHoldId(),
                null,
                null,
                SYSTEM_ACTOR,
                reason,
                AuditAction.WALLET_HOLD_CREATED
        );

        return hold.getHoldId();
    }

    @Override
    @Transactional
    public void release(UUID holdId) {

        Hold hold = holdRepository.findByIdForUpdate(holdId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Hold not found: " + holdId
                ));

        UUID walletId = hold.getWallet().getWalletId();

        Wallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> walletNotFound(walletId));

        hold.release();

        String reason =
                "Funds released for payment " + hold.getPaymentId();

        saveEntry(
                wallet,
                hold.getAmount(),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.HOLD_RELEASE,
                hold.getPaymentId(),
                hold.getHoldId(),
                null,
                null,
                SYSTEM_ACTOR,
                reason,
                AuditAction.WALLET_HOLD_RELEASED
        );

        saveEntry(
                wallet,
                hold.getAmount().negate(),
                BalanceBucket.HELD,
                LedgerEntryType.HOLD_RELEASE,
                hold.getPaymentId(),
                hold.getHoldId(),
                null,
                null,
                SYSTEM_ACTOR,
                reason,
                AuditAction.WALLET_HOLD_RELEASED
        );
    }

    @Override
    @Transactional
    public void capture(UUID holdId) {

        Hold hold = holdRepository.findByIdForUpdate(holdId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Hold not found: " + holdId
                ));

        UUID walletId = hold.getWallet().getWalletId();

        Wallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> walletNotFound(walletId));

        hold.capture();

        saveEntry(
                wallet,
                hold.getAmount().negate(),
                BalanceBucket.HELD,
                LedgerEntryType.PAYMENT,
                hold.getPaymentId(),
                hold.getHoldId(),
                null,
                null,
                SYSTEM_ACTOR,
                "Funds captured for payment " + hold.getPaymentId(),
                AuditAction.WALLET_PAYMENT_CAPTURED
        );
    }

    @Override
    @Transactional(readOnly = true)
    public WalletBalances getBalances(UUID walletId) {

        Wallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> walletNotFound(walletId));

        return new WalletBalances(
                sumBucket(walletId, BalanceBucket.AVAILABLE),
                sumBucket(walletId, BalanceBucket.HELD),
                wallet.getCurrency()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransactionView> getTransactionHistory(UUID walletId) {

        if (walletId == null || !walletRepository.existsById(walletId)) {
            throw walletNotFound(walletId);
        }

        return ledgerEntryRepository
                .findByWallet_WalletIdOrderByCreatedAtAsc(walletId)
                .stream()
                .map(entry -> new TransactionView(
                        entry.getEntryId(),
                        entry.getType(),
                        entry.getBalanceBucket(),
                        entry.getAmount(),
                        entry.getReason(),
                        entry.getCreatedAt()
                ))
                .toList();
    }

    @Override
    @Transactional
    public UUID createWallet(UUID accountHolderId) {

        if (accountHolderId == null) {
            throw new IllegalArgumentException(
                    "Account holder ID cannot be null"
            );
        }

        if (walletRepository.findByAccountHolderId(accountHolderId)
                .isPresent()) {
            throw new IllegalStateException(
                    "Wallet already exists for account holder "
                            + accountHolderId
            );
        }

        Wallet wallet = walletRepository.save(new Wallet(
                UUID.randomUUID(),
                accountHolderId,
                "EGP"
        ));

        return wallet.getWalletId();
    }

    @Override
    @Transactional(readOnly = true)
    public UUID findWalletId(UUID accountHolderId) {

        return walletRepository.findByAccountHolderId(accountHolderId)
                .map(Wallet::getWalletId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Wallet not found for account holder "
                                + accountHolderId
                ));
    }

    @Override
    @Transactional
    public void credit(
            UUID walletId,
            BigDecimal amount,
            String reason,
            UUID topUpId
    ) {
        validatePositiveAmount(amount);

        if (walletId == null) {
            throw new IllegalArgumentException(
                    "Wallet ID cannot be null"
            );
        }

        if (topUpId == null) {
            throw new IllegalArgumentException(
                    "Top-up ID cannot be null"
            );
        }

        validateReason(reason, "Invalid credit reason");

        Wallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> walletNotFound(walletId));

        TopUp topUp = topUpRepository.findById(topUpId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Top-up not found: " + topUpId
                ));

        if (!topUp.getWallet().getWalletId().equals(walletId)) {
            throw new IllegalArgumentException(
                    "Top-up does not belong to this wallet"
            );
        }

        if (topUp.getStatus() != TopUpStatus.SUCCESSFUL) {
            throw new IllegalStateException(
                    "Only successful top-ups can credit a wallet"
            );
        }

        if (topUp.getAmount().compareTo(amount) != 0) {
            throw new IllegalArgumentException(
                    "Credit amount does not match top-up amount"
            );
        }

        if (ledgerEntryRepository.existsByTopupId(topUpId)) {
            throw new IllegalStateException(
                    "Top-up has already been credited: " + topUpId
            );
        }

        saveEntry(
                wallet,
                amount,
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null,
                null,
                topUpId,
                null,
                SYSTEM_ACTOR,
                reason,
                AuditAction.WALLET_TOP_UP_CREDITED
        );
    }

    @Override
    @Transactional
    public void creditCommission(
            UUID walletId,
            BigDecimal amount,
            UUID paymentId
    ) {
        Wallet wallet = lockWalletForPaymentCredit(
                walletId,
                amount,
                paymentId
        );

        if (ledgerEntryRepository.existsByPaymentIdAndType(
                paymentId,
                LedgerEntryType.COMMISSION
        )) {
            throw new IllegalStateException(
                    "Commission already credited for payment " + paymentId
            );
        }

        saveEntry(
                wallet,
                amount,
                BalanceBucket.AVAILABLE,
                LedgerEntryType.COMMISSION,
                paymentId,
                null,
                null,
                null,
                SYSTEM_ACTOR,
                "Agent commission for payment " + paymentId,
                AuditAction.WALLET_COMMISSION_CREDITED
        );
    }

    @Override
    @Transactional
    public void refund(
            UUID walletId,
            BigDecimal amount,
            UUID paymentId,
            String reason
    ) {
        validateReason(reason, "Invalid refund reason");

        Wallet wallet = lockWalletForPaymentCredit(
                walletId,
                amount,
                paymentId
        );

        if (ledgerEntryRepository.existsByPaymentIdAndType(
                paymentId,
                LedgerEntryType.REFUND
        )) {
            throw new IllegalStateException(
                    "Payment already refunded: " + paymentId
            );
        }

        saveEntry(
                wallet,
                amount,
                BalanceBucket.AVAILABLE,
                LedgerEntryType.REFUND,
                paymentId,
                null,
                null,
                null,
                SYSTEM_ACTOR,
                reason,
                AuditAction.WALLET_REFUND_CREDITED
        );
    }

    @Override
    @Transactional
    public void adjust(
            UUID originalEntryId,
            BigDecimal amount,
            String reason,
            String actor
    ) {
        try {
            applyAdjustment(originalEntryId, amount, reason, actor);
        } catch (RuntimeException exception) {
            // The whole adjustment rolls back, but the rejected attempt
            // must stay visible in the audit log (US-05 AC-05).
            recordRejectedAdjustment(
                    originalEntryId,
                    amount,
                    actor,
                    exception
            );
            throw exception;
        }
    }

    private void applyAdjustment(
            UUID originalEntryId,
            BigDecimal amount,
            String reason,
            String actor
    ) {
        if (originalEntryId == null) {
            throw new IllegalArgumentException(
                    "Original entry ID cannot be null"
            );
        }

        if (amount == null || amount.signum() == 0) {
            throw new IllegalArgumentException(
                    "Adjustment amount cannot be zero"
            );
        }

        if (amount.scale() > 2 || amount.precision() > 19) {
            throw new IllegalArgumentException(
                    "Amount must fit NUMERIC(19,2)"
            );
        }

        validateReason(reason, "Invalid adjustment reason");

        if (actor == null || actor.isBlank() || actor.length() > 50) {
            throw new IllegalArgumentException(
                    "Invalid adjustment actor"
            );
        }

        LedgerEntry original =
                ledgerEntryRepository.findById(originalEntryId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Ledger entry not found: " + originalEntryId
                        ));

        UUID walletId = original.getWallet().getWalletId();

        Wallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> walletNotFound(walletId));

        BalanceBucket bucket = original.getBalanceBucket();

        BigDecimal after = sumBucket(walletId, bucket).add(amount);

        if (after.signum() < 0) {
            throw new InsufficientFundsException(
                    "Adjustment would make the " + bucket
                            + " balance negative"
            );
        }

        saveEntry(
                wallet,
                amount,
                bucket,
                LedgerEntryType.ADJUSTMENT,
                original.getPaymentId(),
                original.getHoldId(),
                null,
                originalEntryId,
                actor,
                reason,
                AuditAction.WALLET_ADJUSTMENT_APPLIED
        );
    }

    private void recordRejectedAdjustment(
            UUID originalEntryId,
            BigDecimal amount,
            String actor,
            RuntimeException cause
    ) {
        String safeActor = actor == null || actor.isBlank()
                ? "UNKNOWN"
                : truncate(actor, MAX_ACTOR_LENGTH);

        String rejectionReason = truncate(
                "Adjustment rejected: " + cause.getMessage(),
                MAX_REASON_LENGTH
        );

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("originalEntryId", String.valueOf(originalEntryId));
        details.put("attemptedAmount", String.valueOf(amount));
        details.put("rejection", cause.getClass().getSimpleName());

        try {
            // REQUIRES_NEW: survives the rollback of the adjustment.
            auditService.recordRejected(
                    AuditActorType.STAFF,
                    safeActor,
                    AuditAction.WALLET_ADJUSTMENT_REJECTED,
                    LEDGER_ENTRY,
                    String.valueOf(originalEntryId),
                    rejectionReason,
                    details
            );
        } catch (RuntimeException auditFailure) {
            // Never hide the real business error behind an audit error.
            cause.addSuppressed(auditFailure);
        }
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private Wallet lockWalletForPaymentCredit(
            UUID walletId,
            BigDecimal amount,
            UUID paymentId
    ) {
        validatePositiveAmount(amount);

        if (walletId == null) {
            throw new IllegalArgumentException(
                    "Wallet ID cannot be null"
            );
        }

        if (paymentId == null) {
            throw new IllegalArgumentException(
                    "Payment ID cannot be null"
            );
        }

        return walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> walletNotFound(walletId));
    }

    private void validateReason(String reason, String message) {

        if (reason == null
                || reason.isBlank()
                || reason.length() > 255) {
            throw new IllegalArgumentException(message);
        }
    }

    private void validatePositiveAmount(BigDecimal amount) {

        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Amount must be positive"
            );
        }

        if (amount.scale() > 2 || amount.precision() > 19) {
            throw new IllegalArgumentException(
                    "Amount must fit NUMERIC(19,2)"
            );
        }
    }

    private BigDecimal sumBucket(
            UUID walletId,
            BalanceBucket bucket
    ) {
        BigDecimal sum =
                ledgerEntryRepository
                        .sumAmountByWalletAndBucket(walletId, bucket);

        return sum == null
                ? BigDecimal.ZERO.setScale(2)
                : sum;
    }

    private IllegalArgumentException walletNotFound(UUID walletId) {
        return new IllegalArgumentException(
                "Wallet not found: " + walletId
        );
    }

    private void saveEntry(
            Wallet wallet,
            BigDecimal amount,
            BalanceBucket bucket,
            LedgerEntryType type,
            UUID paymentId,
            UUID holdId,
            UUID topUpId,
            UUID adjustmentOfEntryId,
            String actor,
            String reason,
            AuditAction auditAction
    ) {
        LedgerEntry entry = new LedgerEntry(
                UUID.randomUUID(),
                amount,
                bucket,
                type,
                paymentId,
                holdId,
                topUpId,
                actor,
                reason,
                adjustmentOfEntryId,
                LocalDateTime.now()
        );

        entry.assignWallet(wallet);

        // Save the ledger record first because the audit record
        // references it through a foreign key.
        ledgerEntryRepository.saveAndFlush(entry);

        saveAudit(entry, wallet, actor, auditAction, reason);
    }

    private void saveAudit(
            LedgerEntry entry,
            Wallet wallet,
            String actor,
            AuditAction action,
            String reason
    ) {
        Map<String, Object> details = new LinkedHashMap<>();

        details.put("walletId", wallet.getWalletId().toString());
        details.put("ledgerEntryType", entry.getType().name());
        details.put("balanceBucket", entry.getBalanceBucket().name());
        details.put("amount", entry.getAmount().toPlainString());

        if (entry.getHoldId() != null) {
            details.put("holdId", entry.getHoldId().toString());
        }

        if (entry.getPaymentId() != null) {
            details.put("paymentId", entry.getPaymentId().toString());
        }

        if (entry.getTopupId() != null) {
            details.put("topUpId", entry.getTopupId().toString());
        }

        if (entry.getAdjustmentOfEntryId() != null) {
            details.put(
                    "adjustmentOfEntryId",
                    entry.getAdjustmentOfEntryId().toString()
            );
        }

        // Any failure here must roll back the financial operation.
        auditService.record(
                actorTypeFor(entry.getType()),
                actor,
                action,
                entry,
                reason,
                details
        );
    }

    /**
     * Holds, captures, releases, top-up credits, commissions and refunds
     * are done by the system on behalf of the payment flow. A financial
     * correction (Q-17) is always done by a staff member.
     */
    private AuditActorType actorTypeFor(LedgerEntryType type) {
        return type == LedgerEntryType.ADJUSTMENT
                ? AuditActorType.STAFF
                : AuditActorType.SYSTEM;
    }
}