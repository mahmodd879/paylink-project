package com.paylink.paylink.payment;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByCustomerIdAndIdempotencyKey(
            UUID customerId,
            String idempotencyKey
    );

    List<Payment> findByState(PaymentState state);

    Optional<Payment> findByReference(String reference);

    /**
     * Locks the row while a callback is applied, so two deliveries of the same
     * callback cannot both capture or release the hold (FR-14, hard case #6).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.reference = :reference")
    Optional<Payment> findByReferenceForUpdate(
            @Param("reference") String reference
    );

    List<Payment> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);
}
