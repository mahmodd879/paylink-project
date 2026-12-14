package com.paylink.paylink.payment.port;

/** Raised when a biller is unavailable or returns an error response. */
public class BillerUnavailableException extends RuntimeException {

    public BillerUnavailableException(String message) {
        super(message);
    }
}
