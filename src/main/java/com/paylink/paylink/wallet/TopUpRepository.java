package com.paylink.paylink.wallet;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TopUpRepository extends JpaRepository<TopUp, UUID> {

    List<TopUp> findByWallet_WalletId(UUID walletId);

    List<TopUp> findByCustomerId(UUID customerId);

    List<TopUp> findByAgentId(UUID agentId);

    List<TopUp> findByStatus(TopUpStatus status);
}