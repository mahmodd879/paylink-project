# ADR 0001: Publish after-commit domain events instead of calling Notifications directly

- **Status:** Accepted
- **Date:** 2026-12-13
- **Owners:** Payment Processing (Mariam) with Notifications
- **Related:** FR-13, FR-22, FR-23, hard case #5

## Context
When a payment reaches a conclusive outcome, the customer must be notified by
SMS, email and push. Notification providers are slow and can fail. The payment
result is already final at that moment, and a failing provider must never
change it or force a rollback. Payment Processing and the Notification module
are also written by different members, so Payment Processing must not import
notification classes or depend on their availability to compile and test.

The two realistic options are:

1. **Direct call:** `PaymentService` calls `NotificationService.notify(...)`.
2. **Event:** Payment Processing publishes a domain event; Notifications
   listens.

## Decision
Use Spring's `ApplicationEventPublisher` and publish two shared contracts from
`com.paylink.paylink.events`:

- `PaymentCompleted(paymentId, customerId, reference, amount, occurredAt)`
- `PaymentFailed(paymentId, customerId, reference, amount, reason, occurredAt)`

Payment Processing publishes them only on a **conclusive** outcome:

| Outcome | Event |
|---|---|
| Biller accepted, hold captured (first attempt or retry) | `PaymentCompleted` |
| Biller refused, hold released and payment `REFUNDED` (first attempt or retry) | `PaymentFailed` |
| `UNKNOWN`, still unknown after a retry | none |
| Rejected before any hold (fraud, insufficient funds, expired inquiry) | none |
| Replay of an idempotency key | none (only the first attempt publishes) |

Listeners must be declared as
`@TransactionalEventListener(phase = AFTER_COMMIT)`, so a notification is never
sent for a payment that was rolled back and a notification failure cannot undo
a payment. The notification module owns the listener, the retry of failed
notifications (FR-23) and the one-row-per-channel idempotency.

Implementation: `PaymentServiceImpl.publishCompleted/publishFailed`,
`PaymentRetryServiceImpl.complete/refund`, wired in `PaymentConfiguration`.

## Consequences
**Positive**
- Payment Processing no longer knows Notifications; either module can be built,
  tested and deployed alone.
- A notification outage cannot change a payment state, satisfying hard case #5.
- The event record is the shared contract; both sides can test against it.
- Adding a new observer (audit, analytics) needs no change in Payment.

**Negative / accepted costs**
- In-process events are lost if the JVM crashes between commit and listener
  execution. For Phase 2 the notification row is the durable record and the
  dispatcher retries; a broker is the Phase 3 fix.
- Events are published inside the payment transaction. Only listeners with
  `AFTER_COMMIT` are safe; a plain `@EventListener` would run before commit.
  This is written in the Javadoc of both publish methods and in the Observer
  pattern note.
- Duplicate delivery is possible (retry job + broker later); consumers must be
  idempotent, as the notification module already is.

## Alternatives considered
- **Direct synchronous call** — rejected: couples modules, makes a notification
  failure part of the payment transaction, and blocks the payment thread.
- **Direct asynchronous call through a `NotificationPort`** — better than a
  direct call, but still makes Payment own the notification intent and its
  retry policy.
- **Message broker in Phase 2** — the right long-term transport, but it adds
  infrastructure that is not available in this phase. The event records are
  shaped so they can be published to a broker later without changing Payment.

## Follow-up
- Mahmoud: when the broker is added, publish the same records to the queue and
  turn the listener into a consumer. No payment code change.
- Notifications: keep the `UNIQUE (payment_id, notification_type, channel)`
  guard so a duplicate event notifies once.
