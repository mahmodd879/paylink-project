package com.paylink.paylink.payment;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentStateMachineTest {

    private final PaymentStateMachine machine = new PaymentStateMachine();

    @Test
    void initiatedCanBeHeldOrRejected() {

        assertTrue(machine.canTransition(
                PaymentState.INITIATED, PaymentState.FUNDS_HELD));
        assertTrue(machine.canTransition(
                PaymentState.INITIATED, PaymentState.REJECTED));
        assertEquals(
                Set.of(PaymentState.FUNDS_HELD, PaymentState.REJECTED),
                machine.allowedTargets(PaymentState.INITIATED)
        );
    }

    @Test
    void initiatedCannotSkipTheHold() {

        assertFalse(machine.canTransition(
                PaymentState.INITIATED, PaymentState.SENT_TO_BILLER));
        assertFalse(machine.canTransition(
                PaymentState.INITIATED, PaymentState.COMPLETED));
        assertFalse(machine.canTransition(
                PaymentState.INITIATED, PaymentState.FAILED));
        assertFalse(machine.canTransition(
                PaymentState.INITIATED, PaymentState.UNKNOWN));
        assertFalse(machine.canTransition(
                PaymentState.INITIATED, PaymentState.REFUNDED));
    }

    @Test
    void fundsHeldOnlyMovesToTheBiller() {

        assertEquals(
                Set.of(PaymentState.SENT_TO_BILLER),
                machine.allowedTargets(PaymentState.FUNDS_HELD)
        );
        assertFalse(machine.canTransition(
                PaymentState.FUNDS_HELD, PaymentState.REJECTED));
        assertFalse(machine.canTransition(
                PaymentState.FUNDS_HELD, PaymentState.COMPLETED));
    }

    @Test
    void sentToBillerHasThreeOutcomes() {

        assertEquals(
                Set.of(
                        PaymentState.COMPLETED,
                        PaymentState.FAILED,
                        PaymentState.UNKNOWN
                ),
                machine.allowedTargets(PaymentState.SENT_TO_BILLER)
        );
    }

    @Test
    void unknownKeepsTheHoldAndCanResolve() {

        assertTrue(machine.canTransition(
                PaymentState.UNKNOWN, PaymentState.UNKNOWN));
        assertTrue(machine.canTransition(
                PaymentState.UNKNOWN, PaymentState.COMPLETED));
        assertTrue(machine.canTransition(
                PaymentState.UNKNOWN, PaymentState.FAILED));
        assertFalse(machine.canTransition(
                PaymentState.UNKNOWN, PaymentState.REFUNDED));
    }

    @Test
    void failedMustBeRefunded() {

        assertEquals(
                Set.of(PaymentState.REFUNDED),
                machine.allowedTargets(PaymentState.FAILED)
        );
        assertFalse(machine.canTransition(
                PaymentState.FAILED, PaymentState.COMPLETED));
        assertFalse(machine.canTransition(
                PaymentState.FAILED, PaymentState.UNKNOWN));
    }

    @Test
    void finalStatesHaveNoOutgoingTransitions() {

        List<PaymentState> finalStates = List.of(
                PaymentState.COMPLETED,
                PaymentState.REJECTED,
                PaymentState.REFUNDED
        );

        for (PaymentState state : finalStates) {
            assertTrue(machine.isFinal(state));
            assertTrue(machine.allowedTargets(state).isEmpty());

            for (PaymentState target : PaymentState.values()) {
                assertFalse(machine.canTransition(state, target));
            }
        }
    }

    @Test
    void nonFinalStatesAreNotFinal() {

        List<PaymentState> nonFinalStates = List.of(
                PaymentState.INITIATED,
                PaymentState.FUNDS_HELD,
                PaymentState.SENT_TO_BILLER,
                PaymentState.UNKNOWN,
                PaymentState.FAILED
        );

        for (PaymentState state : nonFinalStates) {
            assertFalse(machine.isFinal(state));
        }
    }

    @Test
    void selfTransitionIsOnlyAllowedForUnknown() {

        assertTrue(machine.canTransition(
                PaymentState.UNKNOWN, PaymentState.UNKNOWN));

        for (PaymentState state : PaymentState.values()) {
            if (state != PaymentState.UNKNOWN) {
                assertFalse(machine.canTransition(state, state));
            }
        }
    }

    @Test
    void assertTransitionRejectsIllegalMove() {

        assertThrows(
                InvalidPaymentTransitionException.class,
                () -> machine.assertTransition(
                        PaymentState.INITIATED,
                        PaymentState.COMPLETED
                )
        );
    }

    @Test
    void assertTransitionAcceptsLegalMove() {

        assertDoesNotThrow(() -> machine.assertTransition(
                PaymentState.UNKNOWN,
                PaymentState.UNKNOWN
        ));
    }
}
