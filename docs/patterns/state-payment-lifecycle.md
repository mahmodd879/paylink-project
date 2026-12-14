# Pattern Note: State Pattern in the Payment Life Cycle (FR-11)

## Problem
A payment has eight states and must never take an undefined move:

```
INITIATED -> FUNDS_HELD | REJECTED
FUNDS_HELD -> SENT_TO_BILLER
SENT_TO_BILLER -> COMPLETED | FAILED | UNKNOWN
UNKNOWN -> UNKNOWN | COMPLETED | FAILED
FAILED -> REFUNDED
COMPLETED, REJECTED, REFUNDED -> final
```

Two rules matter for money safety:

1. `UNKNOWN` must never auto-refund; the hold stays reserved until the biller
   gives a conclusive answer.
2. `FAILED` must always pass through `REFUNDED`, so a failed payment can never
   leave money held.

Scattering `if (state == ...)` checks through the service makes those rules
easy to break when a new flow is added.

## Solution: State
The allowed moves live in one transition table, `PaymentStateMachine`
(`payment/PaymentStateMachine.java`). The `Payment` entity owns the state and
calls `STATE_MACHINE.assertTransition(from, to)` before every change
(`markFundsHeld`, `markSentToBiller`, `markCompleted`, `markUnknown`,
`markFailed`, `markRefunded`, `reject`). An illegal move throws
`InvalidPaymentTransitionException`, so the service does not need to repeat the
rules.

| Role | In PayLink |
|---|---|
| Context | `Payment` entity |
| State | `PaymentState` enum |
| State table | `PaymentStateMachine.TRANSITIONS` |
| Transition guard | `PaymentStateMachine.assertTransition` |
| Illegal move | `InvalidPaymentTransitionException` -> HTTP 409 |

## Why this shape
- One table can be compared directly with the state diagram in
  `docs/design/payment-state-diagram.puml`.
- The final states are explicit (`allowedTargets` is empty), so no code can
  move a completed or refunded payment by accident.
- `UNKNOWN -> UNKNOWN` is a legal self-transition: a retry that is still
  inconclusive advances the retry counter without changing the state.

## Trade-offs
- The entity depends on a small domain helper. That is acceptable because the
  helper is stateless and holds no infrastructure.
- Adding a state means editing the table; this is intentional, since an
  unlisted state transition should not compile into a silent success.

## Tests
`PaymentStateMachineTest` checks every allowed edge, every rejected edge, the
final states and the two money-safety rules. `PaymentTest` checks that the
entity methods reject illegal moves. The concurrency test also proves that a
losing payment is stored as `REJECTED`, not left in an undefined state.
