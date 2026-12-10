package com.paylink.paylink.payment.inquiry;

/** Raised when the biller reports no outstanding bill to pay. */
public class NoOutstandingBillException extends RuntimeException {

    public NoOutstandingBillException(String message) {
        super(message);
    }
}
