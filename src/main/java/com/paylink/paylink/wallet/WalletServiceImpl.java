
package com.paylink.paylink.wallet;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class WalletServiceImpl implements WalletService {

    @Override
    public UUID hold(UUID walletId, BigDecimal amount, UUID paymentId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void release(UUID holdId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void capture(UUID holdId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public WalletBalances getBalances(UUID walletId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void credit(UUID walletId, BigDecimal amount, String reason, String reference) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
