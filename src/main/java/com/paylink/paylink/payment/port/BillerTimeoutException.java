package com.paylink.paylink.payment.port;

/** Raised when a biller does not answer within the configured timeout. */
public class BillerTimeoutException extends RuntimeException {

    public BillerTimeoutException(String message) {
        super(message);
    }
}
