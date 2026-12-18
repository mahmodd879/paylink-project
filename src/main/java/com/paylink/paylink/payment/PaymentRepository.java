package com.paylink.paylink.payment;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;

import java.time.LocalDateTime;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByCustomerIdAndIdempotencyKey(
            UUID customerId,
            String idempotencyKey
    );

    List<Payment> findByState(PaymentState state);

    Optional<Payment> findByReference(String reference);
    @Query("""
        select new com.paylink.paylink.payment.PaymentReconciliationCandidate(
            p.paymentId,
            p.reference,
            inquiry.billerCode,
            p.billAmount,
            p.state
        )
        from Payment p, BillInquiry inquiry
        where p.billInquiryId = inquiry.inquiryId
          and inquiry.billerCode = :billerCode
          and p.state = com.paylink.paylink.payment.PaymentState.COMPLETED
          and p.createdAt >= :startInclusive
          and p.createdAt < :endExclusive
        """)
List<PaymentReconciliationCandidate> findReconciliationCandidates(
        @Param("billerCode") String billerCode,
        @Param("startInclusive") LocalDateTime startInclusive,
        @Param("endExclusive") LocalDateTime endExclusive
);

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
    @Query("""
        select coalesce(sum(p.totalAmount), 0) from Payment p
        where p.customerId = :customerId
          and p.createdAt >= :since
          and p.state in :states
        """)
BigDecimal sumTotalSince(
        @Param("customerId") UUID customerId,
        @Param("since") LocalDateTime since,
        @Param("states") Collection<PaymentState> states);

@Query("""
        select count(p) from Payment p
        where p.customerId = :customerId
          and p.createdAt >= :since
        """)
long countCreatedSince(
        @Param("customerId") UUID customerId,
        @Param("since") LocalDateTime since);
}
