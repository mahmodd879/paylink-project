package com.paylink.paylink.payment.port;

import com.paylink.paylink.wallet.WalletBalances;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Outbound port for the wallet module owned by Hafsa. The payment module
 * moves money only through holds and never writes ledger entries directly.
 */
public interface WalletPort {

    /** Reserves {@code amount} from the wallet and returns the hold id. */
    UUID hold(UUID walletId, BigDecimal amount, UUID paymentId);

    /** Settles an active hold, moving the reserved money out of the wallet. */
    void capture(UUID holdId);

    /** Cancels an active hold and returns the money to the wallet. */
    void release(UUID holdId);

    /** Returns the current available and held balances of a wallet. */
    WalletBalances getBalances(UUID walletId);

    /**
     * Credits the agent commission of a completed payment (FR-17). The wallet
     * module rejects a second credit for the same payment, so the commission
     * is paid once even if the flow is retried.
     *
     * @param agentId the agent account holder whose wallet receives the money
     */
    void creditCommission(UUID agentId, BigDecimal amount, UUID paymentId);
}
