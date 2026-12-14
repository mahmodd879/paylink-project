package com.paylink.paylink.payment.port;

/** Raised when the catalog does not know the requested biller service. */
public class UnknownBillerServiceException extends RuntimeException {

    public UnknownBillerServiceException(String message) {
        super(message);
    }
}
