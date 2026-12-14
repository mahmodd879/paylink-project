package com.paylink.paylink.payment.port;

/** Result of sending a payment to a biller. */
public enum BillPaymentStatus {
    SUCCESS,
    REFUSED,
    UNKNOWN,
    ERROR
}
