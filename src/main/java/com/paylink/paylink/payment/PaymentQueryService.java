package com.paylink.paylink.payment;

import java.util.List;
import java.util.UUID;

/** Looks up payments for support and for the customer (FR-20). */
public interface PaymentQueryService {

    PaymentDetailView findByReference(String reference);

    /** Lists a customer's payments, newest first (FR-20). */
    List<PaymentSummary> listByCustomer(UUID customerId);
}
