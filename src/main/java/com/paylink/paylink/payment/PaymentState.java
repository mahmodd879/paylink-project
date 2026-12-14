package com.paylink.paylink.payment;

/**
 * Lifecycle states of a payment (FR-11).
 *
 * <p>The flow is intentionally linear: money may only leave the wallet after
 * the hold, and a failed payment must be refunded before it can be closed.
 * While the outcome is {@link #UNKNOWN} the funds stay held and are never
 * refunded automatically.</p>
 */
public enum PaymentState {

    /** Payment request received, nothing validated yet. */
    INITIATED,

    /** Fraud checks passed and the amount is held on the customer wallet. */
    FUNDS_HELD,

    /** Instruction sent to the biller, waiting for its answer. */
    SENT_TO_BILLER,

    /** Biller confirmed the payment. Final state. */
    COMPLETED,

    /** Payment refused before any money was held. Final state. */
    REJECTED,

    /** Biller refused the payment after the hold. Must be refunded. */
    FAILED,

    /** No answer within the timeout. Funds stay held until resolved. */
    UNKNOWN,

    /** Hold released back to the wallet after a failure. Final state. */
    REFUNDED
}
