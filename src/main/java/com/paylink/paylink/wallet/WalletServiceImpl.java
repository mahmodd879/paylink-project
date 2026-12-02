package com.paylink.paylink.wallet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class WalletServiceImpl implements WalletService {

    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final HoldRepository holdRepository;

    public WalletServiceImpl(
            WalletRepository walletRepository,
            LedgerEntryRepository ledgerEntryRepository,
            HoldRepository holdRepository
    ) {
        this.walletRepository = walletRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.holdRepository = holdRepository;
    }

    @Override
    @Transactional
    public UUID hold(UUID walletId, BigDecimal amount, UUID paymentId) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Hold amount must be positive"
            );
        }

        // Lock first: concurrent holds on this wallet now run one by one.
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

        Hold hold = new Hold(UUID.randomUUID(), wallet, paymentId, amount);
        holdRepository.save(hold);

        String reason = "Funds held for payment " + paymentId;

        saveEntry(
                wallet,
                hold.getAmount().negate(),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.HOLD,
                hold,
                reason
        );
        saveEntry(
                wallet,
                hold.getAmount(),
                BalanceBucket.HELD,
                LedgerEntryType.HOLD,
                hold,
                reason
        );

        return hold.getHoldId();
    }

    @Override
    @Transactional
    public void release(UUID holdId) {
        // Lock the hold row first so two releases of the same hold
        // cannot both see it as ACTIVE.
        Hold hold = holdRepository.findByIdForUpdate(holdId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Hold not found: " + holdId
                ));

        UUID walletId = hold.getWallet().getWalletId();

        Wallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> walletNotFound(walletId));

        // Throws IllegalStateException if the hold is not ACTIVE,
        // before any ledger entry is written.
        hold.release();

        String reason = "Funds released for payment " + hold.getPaymentId();

        saveEntry(
                wallet,
                hold.getAmount(),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.HOLD_RELEASE,
                hold,
                reason
        );
        saveEntry(
                wallet,
                hold.getAmount().negate(),
                BalanceBucket.HELD,
                LedgerEntryType.HOLD_RELEASE,
                hold,
                reason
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

        // Throws IllegalStateException if the hold is not ACTIVE,
        // before any ledger entry is written.
        hold.capture();

        // The held money leaves the wallet for good: one HELD entry,
        // nothing goes back to AVAILABLE.
        saveEntry(
                wallet,
                hold.getAmount().negate(),
                BalanceBucket.HELD,
                LedgerEntryType.PAYMENT,
                hold,
                "Funds captured for payment " + hold.getPaymentId()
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
    public void credit(
            UUID walletId,
            BigDecimal amount,
            String reason,
            String reference
    ) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    private BigDecimal sumBucket(UUID walletId, BalanceBucket bucket) {
        BigDecimal sum = ledgerEntryRepository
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
            String reason
    ) {
        LedgerEntry entry = new LedgerEntry(
                UUID.randomUUID(),
                amount,
                bucket,
                type,
                hold.getPaymentId(),
                hold.getHoldId(),
                null,
                "SYSTEM",
                reason,
                null,
                LocalDateTime.now()
        );

        entry.assignWallet(wallet);
        ledgerEntryRepository.save(entry);
    }
}