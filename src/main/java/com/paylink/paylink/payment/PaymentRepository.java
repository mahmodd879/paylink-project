package com.paylink.paylink.payment;

import org.springframework.data.jpa.repository.JpaRepository;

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

    List<Payment> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);
}
