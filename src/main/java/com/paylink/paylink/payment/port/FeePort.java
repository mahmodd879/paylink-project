package com.paylink.paylink.payment.port;

import java.math.BigDecimal;

/**
 * Outbound port for the fees module owned by Nada. The payment module asks
 * this port for the customer fee and the agent commission.
 *
 * <p>Contract:</p>
 * <ul>
 *     <li>{@link #calculateFee} is called once, when the inquiry is created.
 *     The returned fee and total are stored on the inquiry and reused at
 *     payment time (Q-13); the payment flow never recalculates them.</li>
 *     <li>Amounts are EGP with scale 2 and {@code HALF_UP} rounding.</li>
 *     <li>A promotion returns a fee of zero, so the total equals the bill
 *     amount and the commission is zero.</li>
 *     <li>{@link #commission} is called only for an agent-assisted payment
 *     that reached COMPLETED, and is 40% of the service fee.</li>
 * </ul>
 */
public interface FeePort {

    /**
     * Calculates the service fee and the total for a bill amount (FR-9).
     *
     * @param amount the bill amount, without the service fee
     */
    FeeBreakdown calculateFee(BillerKey biller, BigDecimal amount);

    /**
     * Returns the agent commission that follows from a fee.
     * Use {@link FeeBreakdown#fee()}, never {@link FeeBreakdown#total()}.
     */
    BigDecimal commission(FeeBreakdown fee);
}
