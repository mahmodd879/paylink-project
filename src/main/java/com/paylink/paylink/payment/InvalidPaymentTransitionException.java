package com.paylink.paylink.payment;

/** Raised when a payment is asked to move to a state the flow forbids. */
public class InvalidPaymentTransitionException extends RuntimeException {

    public InvalidPaymentTransitionException(String message) {
        super(message);
    }
}
