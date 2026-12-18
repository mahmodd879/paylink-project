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

## Before code

```java
// Every service method repeated the rules, and a missed check could skip a state.
if (payment.getState() == PaymentState.FUNDS_HELD) {
    payment.setState(PaymentState.COMPLETED); // bypasses SENT_TO_BILLER and UNKNOWN
}
if (payment.getState() == PaymentState.UNKNOWN) {
    wallet.release(payment.getHoldId()); // forbidden: auto-refund on UNKNOWN
}
```

## Pattern applied

The allowed moves live in one transition table, `PaymentStateMachine`
(`payment/PaymentStateMachine.java`). The `Payment` entity owns the state and
calls `STATE_MACHINE.assertTransition(from, to)` before every change
(`markFundsHeld`, `markSentToBiller`, `markCompleted`, `markUnknown`,
`markFailed`, `markRefunded`, `reject`). An illegal move throws
`InvalidPaymentTransitionException` (HTTP 409), so the service does not repeat
the rules.

| Role | In PayLink |
|---|---|
| Context | `Payment` entity |
| State | `PaymentState` enum |
| State table | `PaymentStateMachine.TRANSITIONS` |
| Transition guard | `PaymentStateMachine.assertTransition` |
| Illegal move | `InvalidPaymentTransitionException` -> HTTP 409 |

## AI prompt

- **Role:** Java developer implementing the payment life cycle (FR-11).
- **Context:** eight payment states and the allowed transitions above; `Payment`
  is a JPA entity; `PaymentServiceImpl` and `PaymentRetryServiceImpl` move the
  state; the state diagram is in `docs/design/payment-state-diagram.puml`.
- **Constraints:** one transition table only; every entity state method must
  call the guard before changing state; final states have no outgoing move;
  `UNKNOWN -> UNKNOWN` must be allowed for retries that are still inconclusive;
  no automatic refund from `UNKNOWN`; `FAILED -> REFUNDED` is the only way to
  release money after a failure; illegal moves return HTTP 409.
- **Output shape:** `PaymentState` enum, `PaymentStateMachine` with the table
  and guard, guarded methods on `Payment`, `InvalidPaymentTransitionException`,
  TDD tests for every allowed and rejected edge.

## AI answer

The assistant suggested a table-driven state machine keyed by `PaymentState`,
a guard method that throws on an illegal target, and entity methods such as
`markFundsHeld`, `markCompleted`, `markFailed` and `markRefunded` that call the
guard. It also proposed an enum switch inside the service as an alternative.

## Critique

- **Kept the table, rejected the service switch:** the table is the single
  place to compare with the state diagram, and the entity cannot be moved to an
  illegal state by any caller.
- **Kept `UNKNOWN -> UNKNOWN`:** a retry that is still inconclusive advances the
  retry counter without changing the state. Treating `UNKNOWN` as final would
  have blocked retries.
- **No auto-refund:** review made sure `UNKNOWN` has no edge to `REFUNDED` or
  `FAILED`; only a conclusive refusal moves `FAILED -> REFUNDED` after the hold
  is released.
- **Final states:** `allowedTargets` is empty for `COMPLETED`, `REJECTED` and
  `REFUNDED`, so a late or contradictory event is rejected instead of changing
  the record.
- **Entity dependency:** the entity uses a small stateless domain helper. That
  is accepted because it has no infrastructure dependency, and it keeps the
  rule inside the domain.

## Final code

- `src/main/java/com/paylink/paylink/payment/PaymentState.java` — the eight
  states.
- `.../payment/PaymentStateMachine.java` — `TRANSITIONS` table and
  `assertTransition`.
- `.../payment/Payment.java` — guarded state methods and history writes.
- `.../payment/InvalidPaymentTransitionException.java` — mapped to HTTP 409 in
  `ApiExceptionHandler`.
- `.../payment/PaymentServiceImpl.java`, `PaymentRetryServiceImpl.java` — the
  only callers that trigger transitions.

## Tests

`PaymentStateMachineTest` checks every allowed edge, every rejected edge, the
final states and the two money-safety rules. `PaymentTest` checks that the
entity methods reject illegal moves. `ConcurrentPaymentTest` proves that a
losing payment is stored as `REJECTED`, not left in an undefined state.

## Folders

See the single mapping table in [`docs/patterns/README.md`](README.md)
(row: State).
