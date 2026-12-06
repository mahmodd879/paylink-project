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
import static org.junit.jupiter.api.Assertions.assertThrows;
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
    private UUID agentId;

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

        agentId = UUID.randomUUID();

        AccountHolder agentHolder = new AccountHolder(
                agentId,
                HolderType.AGENT,
                "Test Agent",
                "011" + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 8)
        );

        entityManager.persist(agentHolder);
        entityManager.flush();

        entityManager.createNativeQuery("""
            INSERT INTO agent (account_holder_id, agent_code)
            VALUES (:id, :code)
            """)
                .setParameter("id", agentId)
                .setParameter("code", "AG" + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 8))
                .executeUpdate();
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

    @Test
    void requestAgentTopUp_shouldCreatePendingTopUpWithoutMovingMoney() {

        UUID topUpId = topUpService.requestAgentTopUp(
                wallet.getWalletId(),
                agentId,
                new BigDecimal("80.00")
        );

        entityManager.flush();
        entityManager.clear();

        TopUp topUp = topUpRepository.findById(topUpId).orElseThrow();

        assertEquals(TopUpStatus.PENDING, topUp.getStatus());
        assertEquals(TopUpMethod.AGENT_CASH, topUp.getMethod());
        assertEquals(agentId, topUp.getAgentId());

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(
                        walletService.getBalances(wallet.getWalletId())
                                .availableBalance()
                )
        );
    }

    @Test
    void confirmAgentTopUp_shouldCreditWalletAfterAgentConfirms() {

        UUID topUpId = topUpService.requestAgentTopUp(
                wallet.getWalletId(),
                agentId,
                new BigDecimal("80.00")
        );

        entityManager.flush();

        topUpService.confirmAgentTopUp(topUpId, agentId);

        entityManager.flush();
        entityManager.clear();

        assertEquals(
                TopUpStatus.SUCCESSFUL,
                topUpRepository.findById(topUpId).orElseThrow().getStatus()
        );

        assertEquals(
                0,
                new BigDecimal("80.00").compareTo(
                        walletService.getBalances(wallet.getWalletId())
                                .availableBalance()
                )
        );
    }

    @Test
    void confirmAgentTopUp_shouldRejectADifferentAgent() {

        UUID topUpId = topUpService.requestAgentTopUp(
                wallet.getWalletId(),
                agentId,
                new BigDecimal("80.00")
        );

        entityManager.flush();

        assertThrows(
                IllegalArgumentException.class,
                () -> topUpService.confirmAgentTopUp(
                        topUpId,
                        UUID.randomUUID()
                )
        );

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(
                        walletService.getBalances(wallet.getWalletId())
                                .availableBalance()
                )
        );
    }
    @Test
    void topUpByCard_shouldRejectAmountBelowMinimum() {

        assertThrows(
                IllegalArgumentException.class,
                () -> topUpService.topUpByCard(
                        wallet.getWalletId(),
                        new BigDecimal("9.99")
                )
        );
    }

    @Test
    void topUpByCard_shouldRejectAmountAboveMaximum() {

        assertThrows(
                IllegalArgumentException.class,
                () -> topUpService.topUpByCard(
                        wallet.getWalletId(),
                        new BigDecimal("10000.01")
                )
        );
    }

    @Test
    void requestAgentTopUp_shouldRejectAmountAboveMaximum() {

        assertThrows(
                IllegalArgumentException.class,
                () -> topUpService.requestAgentTopUp(
                        wallet.getWalletId(),
                        agentId,
                        new BigDecimal("10000.01")
                )
        );
    }
}