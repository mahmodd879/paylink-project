package com.paylink.paylink.wallet;

import com.paylink.paylink.account.AccountHolder;
import com.paylink.paylink.account.HolderType;
import com.paylink.paylink.account.Customer;
import com.paylink.paylink.account.Agent;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class TopUpRepositoryTest {

    @Autowired
    private TopUpRepository topUpRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private EntityManager entityManager;

    // -------------------- Test Data Helpers --------------------

    private Wallet createWallet(String phone) {

        AccountHolder holder = new AccountHolder(
                UUID.randomUUID(),
                HolderType.CUSTOMER,
                "Test Wallet Owner",
                phone
        );

        entityManager.persist(holder);

        Wallet wallet = new Wallet(
                UUID.randomUUID(),
                holder.getAccountHolderId(),
                "EGP"
        );

        return walletRepository.saveAndFlush(wallet);
    }

    private UUID createCustomer(String phone, String email) {

        AccountHolder holder = new AccountHolder(
                UUID.randomUUID(),
                HolderType.CUSTOMER,
                "Test Customer",
                phone
        );

        entityManager.persist(holder);

        Customer customer = new Customer(
                holder,
                email,
                "hashed-password"
        );

        entityManager.persist(customer);
        entityManager.flush();

        return holder.getAccountHolderId();
    }

    private UUID createAgent(String phone, String agentCode) {

        AccountHolder holder = new AccountHolder(
                UUID.randomUUID(),
                HolderType.AGENT,
                "Test Agent",
                phone
        );

        entityManager.persist(holder);

        Agent agent = new Agent(
                holder,
                agentCode
        );

        entityManager.persist(agent);
        entityManager.flush();

        return holder.getAccountHolderId();
    }

    private TopUp createCardTopUp(
            Wallet wallet,
            UUID customerId,
            String amount
    ) {

        return new TopUp(
                UUID.randomUUID(),
                wallet,
                customerId,
                null,
                new BigDecimal(amount),
                TopUpMethod.SIMULATED_CARD
        );
    }

    private TopUp createAgentCashTopUp(
            Wallet wallet,
            UUID customerId,
            UUID agentId,
            String amount
    ) {

        return new TopUp(
                UUID.randomUUID(),
                wallet,
                customerId,
                agentId,
                new BigDecimal(amount),
                TopUpMethod.AGENT_CASH
        );
    }

    // -------------------- Repository Tests --------------------

    @Test
    void findByWallet_WalletId_shouldReturnTopUpsForSpecificWallet() {

        // Arrange
        Wallet wallet = createWallet("01011111111");
        Wallet anotherWallet = createWallet("01022222222");

        UUID customerId = createCustomer(
                "01033333333",
                "customer1@test.com"
        );

        UUID anotherCustomerId = createCustomer(
                "01044444444",
                "customer2@test.com"
        );

        TopUp firstTopUp = createCardTopUp(
                wallet,
                customerId,
                "100.00"
        );

        TopUp secondTopUp = createCardTopUp(
                wallet,
                customerId,
                "200.00"
        );

        TopUp anotherWalletTopUp = createCardTopUp(
                anotherWallet,
                anotherCustomerId,
                "300.00"
        );

        topUpRepository.saveAllAndFlush(
                List.of(
                        firstTopUp,
                        anotherWalletTopUp,
                        secondTopUp
                )
        );

        entityManager.clear();

        // Act
        List<TopUp> result = topUpRepository.findByWallet_WalletId(
                wallet.getWalletId()
        );

        // Assert
        assertEquals(2, result.size());

        assertTrue(
                result.stream().anyMatch(
                        topUp -> topUp.getTopUpId()
                                .equals(firstTopUp.getTopUpId())
                )
        );

        assertTrue(
                result.stream().anyMatch(
                        topUp -> topUp.getTopUpId()
                                .equals(secondTopUp.getTopUpId())
                )
        );
    }

    @Test
    void findByCustomerId_shouldReturnTopUpsForSpecificCustomer() {

        // Arrange
        Wallet wallet = createWallet("01055555555");

        UUID customerId = createCustomer(
                "01066666666",
                "customer3@test.com"
        );

        UUID anotherCustomerId = createCustomer(
                "01077777777",
                "customer4@test.com"
        );

        TopUp firstTopUp = createCardTopUp(
                wallet,
                customerId,
                "100.00"
        );

        TopUp secondTopUp = createCardTopUp(
                wallet,
                customerId,
                "150.00"
        );

        TopUp anotherCustomerTopUp = createCardTopUp(
                wallet,
                anotherCustomerId,
                "200.00"
        );

        topUpRepository.saveAllAndFlush(
                List.of(
                        firstTopUp,
                        anotherCustomerTopUp,
                        secondTopUp
                )
        );

        entityManager.clear();

        // Act
        List<TopUp> result = topUpRepository.findByCustomerId(customerId);

        // Assert
        assertEquals(2, result.size());

        assertTrue(
                result.stream().allMatch(
                        topUp -> topUp.getCustomerId().equals(customerId)
                )
        );
    }

    @Test
    void findByAgentId_shouldReturnTopUpsForSpecificAgent() {

        // Arrange
        Wallet wallet = createWallet("01088888888");

        UUID customerId = createCustomer(
                "01099999991",
                "customer5@test.com"
        );

        UUID agentId = createAgent(
                "01099999992",
                "AGENT-001"
        );

        UUID anotherAgentId = createAgent(
                "01099999993",
                "AGENT-002"
        );

        TopUp firstAgentTopUp = createAgentCashTopUp(
                wallet,
                customerId,
                agentId,
                "100.00"
        );

        TopUp secondAgentTopUp = createAgentCashTopUp(
                wallet,
                customerId,
                agentId,
                "200.00"
        );

        TopUp anotherAgentTopUp = createAgentCashTopUp(
                wallet,
                customerId,
                anotherAgentId,
                "300.00"
        );

        TopUp cardTopUp = createCardTopUp(
                wallet,
                customerId,
                "400.00"
        );

        topUpRepository.saveAllAndFlush(
                List.of(
                        firstAgentTopUp,
                        anotherAgentTopUp,
                        cardTopUp,
                        secondAgentTopUp
                )
        );

        entityManager.clear();

        // Act
        List<TopUp> result = topUpRepository.findByAgentId(agentId);

        // Assert
        assertEquals(2, result.size());

        assertTrue(
                result.stream().allMatch(
                        topUp -> agentId.equals(topUp.getAgentId())
                )
        );
    }

    @Test
    void findByStatus_shouldReturnTopUpsWithMatchingStatus() {

        // Arrange
        Wallet wallet = createWallet("01099999994");

        UUID customerId = createCustomer(
                "01099999995",
                "customer6@test.com"
        );

        TopUp pendingTopUp = createCardTopUp(
                wallet,
                customerId,
                "100.00"
        );

        TopUp successfulTopUp = createCardTopUp(
                wallet,
                customerId,
                "200.00"
        );
        successfulTopUp.markSuccessful();

        TopUp failedTopUp = createCardTopUp(
                wallet,
                customerId,
                "300.00"
        );
        failedTopUp.markFailed();

        topUpRepository.saveAllAndFlush(
                List.of(
                        pendingTopUp,
                        successfulTopUp,
                        failedTopUp
                )
        );

        entityManager.clear();

        // Act
        List<TopUp> pendingResults =
                topUpRepository.findByStatus(TopUpStatus.PENDING);

        List<TopUp> successfulResults =
                topUpRepository.findByStatus(TopUpStatus.SUCCESSFUL);

        List<TopUp> failedResults =
                topUpRepository.findByStatus(TopUpStatus.FAILED);

        // Assert
        assertEquals(1, pendingResults.size());
        assertEquals(1, successfulResults.size());
        assertEquals(1, failedResults.size());

        assertEquals(
                pendingTopUp.getTopUpId(),
                pendingResults.get(0).getTopUpId()
        );

        assertEquals(
                successfulTopUp.getTopUpId(),
                successfulResults.get(0).getTopUpId()
        );

        assertEquals(
                failedTopUp.getTopUpId(),
                failedResults.get(0).getTopUpId()
        );
    }
}