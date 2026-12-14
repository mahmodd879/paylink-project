package com.paylink.paylink.payment;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Guards the payment lifecycle described in the state diagram (FR-11).
 *
 * <p>This is the State pattern: the allowed moves live in one table instead of
 * being scattered across {@code if} branches inside the service. Any transition
 * that is not listed is rejected, which protects two business rules:</p>
 * <ul>
 *     <li>{@link PaymentState#UNKNOWN} never auto-refunds: it can only stay
 *     unknown or be resolved later to completed/failed.</li>
 *     <li>{@link PaymentState#FAILED} can only move to
 *     {@link PaymentState#REFUNDED}, so a failure always releases the hold.</li>
 * </ul>
 */
public class PaymentStateMachine {

    private static final Map<PaymentState, Set<PaymentState>> TRANSITIONS =
            buildTransitions();

    private static Map<PaymentState, Set<PaymentState>> buildTransitions() {
        Map<PaymentState, Set<PaymentState>> transitions =
                new EnumMap<>(PaymentState.class);

        transitions.put(
                PaymentState.INITIATED,
                EnumSet.of(PaymentState.FUNDS_HELD, PaymentState.REJECTED)
        );
        transitions.put(
                PaymentState.FUNDS_HELD,
                EnumSet.of(PaymentState.SENT_TO_BILLER)
        );
        transitions.put(
                PaymentState.SENT_TO_BILLER,
                EnumSet.of(
                        PaymentState.COMPLETED,
                        PaymentState.FAILED,
                        PaymentState.UNKNOWN
                )
        );
        transitions.put(
                PaymentState.UNKNOWN,
                EnumSet.of(
                        PaymentState.UNKNOWN,
                        PaymentState.COMPLETED,
                        PaymentState.FAILED
                )
        );
        transitions.put(
                PaymentState.FAILED,
                EnumSet.of(PaymentState.REFUNDED)
        );
        transitions.put(PaymentState.COMPLETED, EnumSet.noneOf(PaymentState.class));
        transitions.put(PaymentState.REJECTED, EnumSet.noneOf(PaymentState.class));
        transitions.put(PaymentState.REFUNDED, EnumSet.noneOf(PaymentState.class));

        return Collections.unmodifiableMap(transitions);
    }

    /** Returns the states reachable from {@code from}; empty for final states. */
    public Set<PaymentState> allowedTargets(PaymentState from) {
        return Collections.unmodifiableSet(TRANSITIONS.get(from));
    }

    /** Tells whether {@code from} may legally move to {@code to}. */
    public boolean canTransition(PaymentState from, PaymentState to) {
        return TRANSITIONS.get(from).contains(to);
    }

    /** Tells whether the state ends the lifecycle. */
    public boolean isFinal(PaymentState state) {
        return TRANSITIONS.get(state).isEmpty();
    }

    /** Rejects any move the state diagram does not allow. */
    public void assertTransition(PaymentState from, PaymentState to) {
        if (!canTransition(from, to)) {
            throw new InvalidPaymentTransitionException(
                    "Illegal payment transition: " + from + " -> " + to
            );
        }
    }
}
