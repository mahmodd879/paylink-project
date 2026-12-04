package com.paylink.paylink.wallet;

import com.paylink.paylink.account.AccountHolder;
import com.paylink.paylink.account.HolderType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest
@Transactional
class TopUpServiceIntegrationTest {

    @Autowired
    private TopUpService topUpService;

    @Autowired
    private WalletService walletService;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private TopUpRepository topUpRepository;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private CardGateway cardGateway;

    private Wallet wallet;

    @BeforeEach
    void setUp() {
        UUID customerId = UUID.randomUUID();

        AccountHolder accountHolder = new AccountHolder(
                customerId,
                HolderType.CUSTOMER,
                "Top-up Test Customer",
                "010" + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 8)
        );

        entityManager.persist(accountHolder);
        entityManager.flush();

        entityManager.createNativeQuery("""
            INSERT INTO customer (
                account_holder_id,
                email,
                password_hash,
                verification_level
            )
            VALUES (
                :customerId,
                :email,
                :passwordHash,
                'BASIC'
            )
            """)
                .setParameter("customerId", customerId)
                .setParameter("email", "topup-" + customerId + "@example.com")
                .setParameter("passwordHash", "test-password-hash")
                .executeUpdate();

        wallet = new Wallet(UUID.randomUUID(), customerId, "EGP");

        walletRepository.saveAndFlush(wallet);
    }

    @Test
    void topUpByCard_shouldCreditWalletWhenCardChargeSucceeds() {

        when(cardGateway.charge(any(), any())).thenReturn(true);

        UUID topUpId = topUpService.topUpByCard(
                wallet.getWalletId(),
                new BigDecimal("50.00")
        );

        entityManager.flush();
        entityManager.clear();

        assertEquals(
                TopUpStatus.SUCCESSFUL,
                topUpRepository.findById(topUpId).orElseThrow().getStatus()
        );

        assertEquals(
                0,
                new BigDecimal("50.00").compareTo(
                        walletService.getBalances(wallet.getWalletId())
                                .availableBalance()
                )
        );
    }

    @Test
    void topUpByCard_shouldNotCreditWalletWhenCardChargeFails() {

        when(cardGateway.charge(any(), any())).thenReturn(false);

        UUID topUpId = topUpService.topUpByCard(
                wallet.getWalletId(),
                new BigDecimal("50.00")
        );

        entityManager.flush();
        entityManager.clear();

        assertEquals(
                TopUpStatus.FAILED,
                topUpRepository.findById(topUpId).orElseThrow().getStatus()
        );

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(
                        walletService.getBalances(wallet.getWalletId())
                                .availableBalance()
                )
        );
    }
}