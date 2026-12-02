package com.paylink.paylink.wallet;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HoldRepository extends JpaRepository<Hold, UUID> {

    List<Hold> findByWallet_WalletId(UUID walletId);

    Optional<Hold> findByPaymentId(UUID paymentId);

    List<Hold> findByStatus(HoldStatus status);
}