package com.paylink.paylink.payment;

/** Orchestrates a bill payment from inquiry to a final outcome (FR-9). */
public interface PaymentService {

    PaymentView pay(PaymentRequest request);

    /**
     * Applies an asynchronous biller callback for a payment that is still
     * {@link PaymentState#UNKNOWN} (FR-14).
     *
     * @param paymentReference our {@code PAY-...} reference sent to the biller
     * @param success          {@code true} when the biller confirms the debit
     * @param billerRef        the biller transaction id (falls back to the
     *                         payment reference when blank)
     * @param failureReason    the biller message for a failed callback
     * @return whether the result was applied, ignored as a duplicate, or
     *         rejected because it contradicts the current state
     */
    BillerCallbackOutcome applyBillerResult(
            String paymentReference,
            boolean success,
            String billerRef,
            String failureReason
    );
}
