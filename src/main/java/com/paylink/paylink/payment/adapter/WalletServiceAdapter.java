package com.paylink.paylink.payment.adapter;

import com.paylink.paylink.payment.port.WalletPort;
import com.paylink.paylink.wallet.WalletBalances;
import com.paylink.paylink.wallet.WalletService;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Connects the payment port to Hafsa's wallet service. The payment module
 * still moves money only through holds, captures and releases.
 */
public class WalletServiceAdapter implements WalletPort {

    private final WalletService wallet;

    public WalletServiceAdapter(WalletService wallet) {
        this.wallet = Objects.requireNonNull(wallet, "wallet");
    }

    @Override
    public UUID hold(UUID walletId, BigDecimal amount, UUID paymentId) {
        return wallet.hold(walletId, amount, paymentId);
    }

    @Override
    public void capture(UUID holdId) {
        wallet.capture(holdId);
    }

    @Override
    public void release(UUID holdId) {
        wallet.release(holdId);
    }

    @Override
    public WalletBalances getBalances(UUID walletId) {
        return wallet.getBalances(walletId);
    }

    @Override
    public void creditCommission(
            UUID agentId,
            BigDecimal amount,
            UUID paymentId
    ) {
        wallet.creditCommission(
                wallet.findWalletId(agentId),
                amount,
                paymentId
        );
    }
}
