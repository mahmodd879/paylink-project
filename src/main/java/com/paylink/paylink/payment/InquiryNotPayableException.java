package com.paylink.paylink.payment;

/** Raised when a bill inquiry cannot be paid (missing, used or expired). */
public class InquiryNotPayableException extends RuntimeException {

    public InquiryNotPayableException(String message) {
        super(message);
    }
}
