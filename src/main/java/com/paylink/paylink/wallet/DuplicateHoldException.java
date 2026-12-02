package com.paylink.paylink.wallet;

public class DuplicateHoldException extends RuntimeException {
    public DuplicateHoldException(String message) {
        super(message);
    }
}