package com.paylink.paylink.wallet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class TopUpServiceImpl implements TopUpService {

    private final WalletRepository walletRepository;
    private final TopUpRepository topUpRepository;
    private final WalletService walletService;
    private final CardGateway cardGateway;
    private final TopUpLimitsProperties limits;

    public TopUpServiceImpl(
            WalletRepository walletRepository,
            TopUpRepository topUpRepository,
            WalletService walletService,
            CardGateway cardGateway,
            TopUpLimitsProperties limits
    ) {
        this.walletRepository = walletRepository;
        this.topUpRepository = topUpRepository;
        this.walletService = walletService;
        this.cardGateway = cardGateway;
        this.limits = limits;
    }

    @Override
    @Transactional
    public UUID topUpByCard(UUID walletId, BigDecimal amount) {

        validateLimits(amount);
        Wallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Wallet not found: " + walletId
                ));

        UUID customerId = wallet.getAccountHolderId();

        TopUp topUp = topUpRepository.save(new TopUp(
                UUID.randomUUID(),
                wallet,
                customerId,
                null,
                amount,
                TopUpMethod.SIMULATED_CARD
        ));

        if (cardGateway.charge(customerId, topUp.getAmount())) {
            topUp.markSuccessful();
            topUpRepository.saveAndFlush(topUp);

            walletService.credit(
                    walletId,
                    topUp.getAmount(),
                    "Card top-up " + topUp.getTopUpId(),
                    topUp.getTopUpId()
            );
        } else {
            topUp.markFailed();
        }

        return topUp.getTopUpId();
    }
    @Override
    @Transactional
    public UUID requestAgentTopUp(
            UUID walletId,
            UUID agentId,
            BigDecimal amount
    ) {
        validateLimits(amount);
        Wallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Wallet not found: " + walletId
                ));

        TopUp topUp = topUpRepository.save(new TopUp(
                UUID.randomUUID(),
                wallet,
                wallet.getAccountHolderId(),
                agentId,
                amount,
                TopUpMethod.AGENT_CASH
        ));

        return topUp.getTopUpId();
    }

    @Override
    @Transactional
    public void confirmAgentTopUp(UUID topUpId, UUID agentId) {

        TopUp topUp = topUpRepository.findById(topUpId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Top-up not found: " + topUpId
                ));

        if (topUp.getMethod() != TopUpMethod.AGENT_CASH
                || topUp.getAgentId() == null
                || !topUp.getAgentId().equals(agentId)) {
            throw new IllegalArgumentException(
                    "Agent is not allowed to confirm this top-up"
            );
        }

        topUp.markSuccessful();
        topUpRepository.saveAndFlush(topUp);

        walletService.credit(
                topUp.getWallet().getWalletId(),
                topUp.getAmount(),
                "Agent cash top-up " + topUp.getTopUpId(),
                topUp.getTopUpId()
        );
    }

    private void validateLimits(BigDecimal amount) {

        if (amount == null) {
            throw new IllegalArgumentException(
                    "Top-up amount cannot be null"
            );
        }

        if (amount.compareTo(limits.minAmount()) < 0) {
            throw new IllegalArgumentException(
                    "Top-up amount is below the minimum of "
                            + limits.minAmount()
            );
        }

        if (amount.compareTo(limits.maxAmount()) > 0) {
            throw new IllegalArgumentException(
                    "Top-up amount is above the maximum of "
                            + limits.maxAmount()
            );
        }
    }
}