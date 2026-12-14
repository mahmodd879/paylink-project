package com.paylink.paylink.payment.adapter;

import com.paylink.paylink.wallet.WalletBalances;
import com.paylink.paylink.wallet.WalletService;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The payment port delegates to Hafsa's wallet service unchanged. */
class WalletServiceAdapterTest {

    private final WalletService wallet = mock(WalletService.class);
    private final WalletServiceAdapter adapter =
            new WalletServiceAdapter(wallet);

    @Test
    void hold_delegatesAndReturnsTheHoldId() {

        UUID walletId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("352.50");

        when(wallet.hold(walletId, amount, paymentId))
                .thenReturn(holdId);

        assertEquals(holdId, adapter.hold(walletId, amount, paymentId));
    }

    @Test
    void capture_releaseAndBalances_delegate() {

        UUID holdId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        WalletBalances balances = new WalletBalances(
                new BigDecimal("100.00"),
                new BigDecimal("50.00"),
                "EGP"
        );

        when(wallet.getBalances(walletId)).thenReturn(balances);

        adapter.capture(holdId);
        adapter.release(holdId);

        assertSame(balances, adapter.getBalances(walletId));

        verify(wallet).capture(holdId);
        verify(wallet).release(holdId);
        verify(wallet).getBalances(walletId);
    }

    @Test
    void creditCommission_resolvesTheAgentWalletAndCreditsIt() {

        UUID agentId = UUID.randomUUID();
        UUID agentWalletId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        BigDecimal commission = new BigDecimal("2.00");

        when(wallet.findWalletId(agentId)).thenReturn(agentWalletId);

        adapter.creditCommission(agentId, commission, paymentId);

        verify(wallet).creditCommission(
                agentWalletId,
                commission,
                paymentId
        );
    }
}
