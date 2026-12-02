package com.paylink.paylink.wallet;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HoldRepository extends JpaRepository<Hold, UUID> {

    List<Hold> findByWallet_WalletId(UUID walletId);

    Optional<Hold> findByPaymentId(UUID paymentId);

    List<Hold> findByStatus(HoldStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Hold h where h.holdId = :holdId")
    Optional<Hold> findByIdForUpdate(@Param("holdId") UUID holdId);
}