package com.paylink.paylink.wallet;

import com.paylink.paylink.audit.AuditAction;
import com.paylink.paylink.audit.AuditActorType;
import com.paylink.paylink.audit.AuditService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.List;

@Service
public class WalletServiceImpl implements WalletService {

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
    @Transactional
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

        String reason =
                "Funds held for payment " + paymentId;

        saveEntry(
                wallet,
                amount.negate(),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.HOLD,
                hold,
                null,
                reason,
                AuditAction.WALLET_HOLD_CREATED
        );

        saveEntry(
                wallet,
                amount,
                BalanceBucket.HELD,
                LedgerEntryType.HOLD,
                hold,
                null,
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
                hold,
                null,
                reason,
                AuditAction.WALLET_HOLD_RELEASED
        );

        saveEntry(
                wallet,
                hold.getAmount().negate(),
                BalanceBucket.HELD,
                LedgerEntryType.HOLD_RELEASE,
                hold,
                null,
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
                hold,
                null,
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

        if (reason == null
                || reason.isBlank()
                || reason.length() > 255) {
            throw new IllegalArgumentException(
                    "Invalid credit reason"
            );
        }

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
                topUpId,
                reason,
                AuditAction.WALLET_TOP_UP_CREDITED
        );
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
            Hold hold,
            UUID topUpId,
            String reason,
            AuditAction auditAction
    ) {
        UUID paymentId =
                hold == null ? null : hold.getPaymentId();

        UUID holdId =
                hold == null ? null : hold.getHoldId();

        LedgerEntry entry = new LedgerEntry(
                UUID.randomUUID(),
                amount,
                bucket,
                type,
                paymentId,
                holdId,
                topUpId,
                "SYSTEM",
                reason,
                null,
                LocalDateTime.now()
        );

        entry.assignWallet(wallet);

        // Save the ledger record first because the audit record
        // references it through a foreign key.
        ledgerEntryRepository.saveAndFlush(entry);

        saveAudit(entry, wallet, hold, topUpId, auditAction, reason);
    }

    private void saveAudit(
            LedgerEntry entry,
            Wallet wallet,
            Hold hold,
            UUID topUpId,
            AuditAction action,
            String reason
    ) {
        Map<String, Object> details = new LinkedHashMap<>();

        details.put("walletId", wallet.getWalletId().toString());
        details.put("ledgerEntryType", entry.getType().name());
        details.put("balanceBucket", entry.getBalanceBucket().name());
        details.put("amount", entry.getAmount().toPlainString());

        if (hold != null) {
            details.put("holdId", hold.getHoldId().toString());
            details.put("paymentId", hold.getPaymentId().toString());
        }

        if (topUpId != null) {
            details.put("topUpId", topUpId.toString());
        }

        // Any failure here must roll back the financial operation.
        auditService.record(
                AuditActorType.SYSTEM,
                "SYSTEM",
                action,
                entry,
                reason,
                details
        );
    }
}