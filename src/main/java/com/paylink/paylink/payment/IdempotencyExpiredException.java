package com.paylink.paylink.payment;

/**
 * Raised when an idempotency key is replayed after its retention window
 * (FR-10, Q-09). The original payment row stays untouched; the client must
 * submit a new request with a new key.
 */
public class IdempotencyExpiredException extends RuntimeException {

    public IdempotencyExpiredException(String message) {
        super(message);
    }
}
