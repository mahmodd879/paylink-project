package com.paylink.paylink.payment.port;

/** Raised when the customer input does not match the biller catalog. */
public class InvalidBillerInputException extends RuntimeException {

    public InvalidBillerInputException(String message) {
        super(message);
    }
}
