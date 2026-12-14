package com.paylink.paylink.payment.port.fake;

import com.paylink.paylink.payment.port.WalletPort;
import com.paylink.paylink.wallet.InsufficientFundsException;
import com.paylink.paylink.wallet.WalletBalances;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * In-memory wallet used by payment tests. It mirrors the observable
 * behaviour of WalletService: holds move money from available to held and
 * capture or release resolve the reservation.
 */
public class FakeWalletPort implements WalletPort {

    private static final String CURRENCY = "EGP";

    private final Map<UUID, BigDecimal> available = new HashMap<>();
    private final Map<UUID, BigDecimal> held = new HashMap<>();
    private final Map<UUID, FakeHold> holds = new HashMap<>();
    private final List<UUID> capturedHolds = new ArrayList<>();
    private final List<UUID> releasedHolds = new ArrayList<>();
    private final List<CommissionCredit> commissions = new ArrayList<>();

    public FakeWalletPort() {
    }

    public FakeWalletPort(UUID walletId, BigDecimal availableBalance) {
        available.put(walletId, availableBalance);
        held.put(walletId, BigDecimal.ZERO);
    }

    @Override
    public UUID hold(UUID walletId, BigDecimal amount, UUID paymentId) {
        BigDecimal current = available(walletId);

        if (current.compareTo(amount) < 0) {
            throw new InsufficientFundsException(
                    "Available balance " + current
                            + " is below the requested " + amount
            );
        }

        available.put(walletId, current.subtract(amount));
        held.put(walletId, held(walletId).add(amount));

        UUID holdId = UUID.randomUUID();
        holds.put(holdId, new FakeHold(walletId, amount, paymentId));
        return holdId;
    }

    @Override
    public void capture(UUID holdId) {
        FakeHold hold = requireActive(holdId);
        hold.active = false;
        held.put(hold.walletId, held(hold.walletId).subtract(hold.amount));
        capturedHolds.add(holdId);
    }

    @Override
    public void release(UUID holdId) {
        FakeHold hold = requireActive(holdId);
        hold.active = false;
        held.put(hold.walletId, held(hold.walletId).subtract(hold.amount));
        available.put(
                hold.walletId,
                available(hold.walletId).add(hold.amount)
        );
        releasedHolds.add(holdId);
    }

    @Override
    public WalletBalances getBalances(UUID walletId) {
        return new WalletBalances(
                available(walletId),
                held(walletId),
                CURRENCY
        );
    }

    public List<UUID> capturedHolds() {
        return List.copyOf(capturedHolds);
    }

    public List<UUID> releasedHolds() {
        return List.copyOf(releasedHolds);
    }

    @Override
    public void creditCommission(
            UUID agentId,
            BigDecimal amount,
            UUID paymentId
    ) {
        commissions.add(new CommissionCredit(agentId, amount, paymentId));
    }

    public List<CommissionCredit> commissions() {
        return List.copyOf(commissions);
    }

    /** One commission credit recorded by the payment flow (FR-17). */
    public record CommissionCredit(
            UUID agentId,
            BigDecimal amount,
            UUID paymentId
    ) {
    }

    private FakeHold requireActive(UUID holdId) {
        FakeHold hold = holds.get(holdId);

        if (hold == null) {
            throw new IllegalArgumentException("Unknown hold: " + holdId);
        }

        if (!hold.active) {
            throw new IllegalStateException(
                    "Hold is already resolved: " + holdId
            );
        }

        return hold;
    }

    private BigDecimal available(UUID walletId) {
        return available.getOrDefault(walletId, BigDecimal.ZERO);
    }

    private BigDecimal held(UUID walletId) {
        return held.getOrDefault(walletId, BigDecimal.ZERO);
    }

    private static final class FakeHold {

        private final UUID walletId;
        private final BigDecimal amount;
        private final UUID paymentId;
        private boolean active = true;

        private FakeHold(UUID walletId, BigDecimal amount, UUID paymentId) {
            this.walletId = walletId;
            this.amount = amount;
            this.paymentId = paymentId;
        }
    }
}
