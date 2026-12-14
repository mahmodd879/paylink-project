package com.paylink.paylink.payment;

/**
 * Raised when a payment cannot be retried: it is missing, not UNKNOWN, or
 * has already used all of its status checks (FR-13).
 */
public class PaymentNotRetryableException extends RuntimeException {

    public PaymentNotRetryableException(String message) {
        super(message);
    }
}
