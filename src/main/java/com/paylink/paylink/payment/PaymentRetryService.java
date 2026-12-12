package com.paylink.paylink.payment;

import java.util.UUID;

/** Resolves UNKNOWN payments by asking the biller for their status (FR-13). */
public interface PaymentRetryService {

    /** Performs one status check for a single UNKNOWN payment. */
    PaymentView retry(UUID paymentId);

    /** Performs all status checks that are due now; returns how many ran. */
    int processDueRetries();
}
