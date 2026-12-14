package com.paylink.paylink.payment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BillerCallbackLogRepository
        extends JpaRepository<BillerCallbackLog, UUID> {

    /** The callback trail of one payment, newest first (support screens). */
    List<BillerCallbackLog> findByPaymentReferenceOrderByReceivedAtDesc(
            String paymentReference
    );
}
