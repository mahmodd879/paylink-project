package com.paylink.paylink.payment;

/** Looks up one payment and its history for support (FR-20). */
public interface PaymentQueryService {

    PaymentDetailView findByReference(String reference);
}
