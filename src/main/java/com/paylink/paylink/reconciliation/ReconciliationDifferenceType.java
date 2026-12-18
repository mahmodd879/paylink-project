package com.paylink.paylink.reconciliation;

public enum ReconciliationDifferenceType {
    MATCHED,
    MISSING_AT_BILLER,
    MISSING_AT_PAYLINK,
    STATUS_MISMATCH,
    AMOUNT_MISMATCH
}