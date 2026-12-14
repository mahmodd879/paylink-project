package com.paylink.paylink.payment;

/**
 * What happened to one asynchronous biller callback (FR-14).
 *
 * <ul>
 *     <li>{@code APPLIED} - the payment moved to its final state once.</li>
 *     <li>{@code DUPLICATE_IGNORED} - the same outcome was already applied;
 *     nothing changed (hard case #6).</li>
 *     <li>{@code REJECTED} - the callback contradicts the current state or
 *     arrived before the payment became UNKNOWN; the payment is untouched and
 *     the caller should log/alert.</li>
 * </ul>
 */
public enum BillerCallbackOutcome {
    APPLIED,
    DUPLICATE_IGNORED,
    REJECTED
}
