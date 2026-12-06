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

    public TopUpServiceImpl(
            WalletRepository walletRepository,
            TopUpRepository topUpRepository,
            WalletService walletService,
            CardGateway cardGateway
    ) {
        this.walletRepository = walletRepository;
        this.topUpRepository = topUpRepository;
        this.walletService = walletService;
        this.cardGateway = cardGateway;
    }

    @Override
    @Transactional
    public UUID topUpByCard(UUID walletId, BigDecimal amount) {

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
    public UUID requestAgentTopUp(
            UUID walletId,
            UUID agentId,
            BigDecimal amount
    ) {
        throw new UnsupportedOperationException("not implemented yet");
    }

    @Override
    public void confirmAgentTopUp(UUID topUpId, UUID agentId) {
        throw new UnsupportedOperationException("not implemented yet");
    }
}