package com.paylink.paylink.payment.inquiry;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface BillInquiryRepository
        extends JpaRepository<BillInquiry, UUID> {

    Optional<BillInquiry> findByIdAndCustomerId(
            UUID inquiryId,
            UUID customerId
    );
}
