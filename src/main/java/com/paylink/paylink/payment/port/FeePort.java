package com.paylink.paylink.payment.port;

import java.math.BigDecimal;

/**
 * Outbound port for the fees module owned by Nada. The payment module asks
 * this port for the customer fee and the agent commission.
 */
public interface FeePort {

    /** Calculates the service fee and the total for a bill amount (FR-9). */
    FeeBreakdown calculateFee(BillerKey biller, BigDecimal amount);

    /** Returns the agent commission that follows from a fee. */
    BigDecimal commission(FeeBreakdown fee);
}
