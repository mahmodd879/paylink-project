package com.paylink.paylink.payment;

/**
 * Raised when an idempotency key is reused for a different request
 * (FR-10, hard case #1). The first request wins; the second is rejected.
 */
public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException(String message) {
        super(message);
    }
}
