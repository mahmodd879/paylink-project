# Pattern Note: Idempotent Payment Requests (FR-10)

## Problem
A customer presses "Pay", the network drops the response and the client retries.
Without protection the customer is charged twice, two holds are created and the
biller receives two instructions. The same happens when a mobile app retries a
timeout automatically.

## Solution: Idempotent Consumer
The payment endpoint requires an `Idempotency-Key` header. The key is stored on
the payment row with a unique constraint on `(customer_id, idempotency_key)`.

The flow is:

1. **Before any side effect**, look up the key:
   `findByCustomerIdAndIdempotencyKey`.
2. If a payment exists, check the key's age first:
   - Older than `paylink.payment.idempotency-retention` (default `24h`,
     FR-10 / Q-09) -> `IdempotencyExpiredException` -> HTTP 409. The original
     payment row is kept as the financial record and nothing is charged again.
   - Within the window, compare the SHA-256 hash of the request with the stored
     hash.
     - Same hash -> return the original `PaymentView` and history; no second
       hold, ledger entry or biller call (FR-10 AC-01).
     - Different hash -> `IdempotencyConflictException` -> HTTP 409, original
       payment unchanged (AC-03).
3. If no payment exists, run the normal flow. The unique constraint on the
   database is the final guard for two simultaneous requests (AC-04).

The bill inquiry is marked `USED` only **after** the wallet hold succeeds, so a
rejected payment does not consume the inquiry and the customer can retry with
money in the wallet.

## Why this shape
- The key is scoped per customer, so two customers can use the same value
  without colliding (Q-09 team assumption).
- The request hash catches a reused key with different amount/service instead
  of silently returning the old result.
- The database constraint is what makes the guarantee hold under concurrency;
  an application-only check would race.

## Expiry window (FR-10, Q-09)
Q-09 proposes keeping keys for 24 hours. The window is
`paylink.payment.idempotency-retention`, default `24h`, so the number lives in
configuration and can be shortened in a demo or a test. The expiry moment is
derived from `payment.created_at + retention`; no extra column can drift from
the payment row.

After the window:

- the key is **not** reusable for a new payment; the request is rejected with
  HTTP 409 `Idempotency key has expired`;
- the original payment and its history stay untouched as the financial record;
- the key still occupies the `(customer_id, idempotency_key)` unique index, so
  two customers can never collide and a customer cannot silently replay an old
  payment much later.

This is deliberately stricter than "allow reuse after 24h": a customer who
wants to pay the same bill again must start a new inquiry and use a new key,
which keeps the money trail unambiguous.

## Asynchronous callback (FR-14, hard case #6)
TopUpNet answers "accepted" and confirms later through a callback. The
callback endpoint (Biller Integration) calls:

```java
BillerCallbackOutcome applyBillerResult(
        String paymentReference,
        boolean success,
        String billerRef,
        String failureReason
);
```

Rules:

- the payment row is locked (`findByReferenceForUpdate`) before it is read, so
  two deliveries of the same callback cannot both capture or release the hold;
- only a payment in `UNKNOWN` can be resolved; a late success captures the hold,
  credits the agent commission and publishes `PaymentCompleted`, a failure
  releases the hold and publishes `PaymentFailed`;
- the same outcome again returns `DUPLICATE_IGNORED` and changes nothing;
- a contradictory callback (success after `REFUNDED`, failure after
  `COMPLETED`) or one that arrives before the payment is `UNKNOWN` returns
  `REJECTED` and is left for support;
- an unknown reference is `IllegalArgumentException` -> HTTP 404;
- a missing biller reference falls back to our `PAY-...` reference;
- every delivery is written to `callback_log` (V14) with its outcome, so the
  duplicate is logged without being processed again (AC-02).

A first move into `UNKNOWN` (timeout, network error) publishes
`PaymentUnknown`; the hold stays reserved and the customer is told that the
payment is still being processed. The final callback publishes
`PaymentCompleted` or `PaymentFailed` exactly once.

## Tests
`PaymentServiceImplTest`: replay inside the window returns the same payment
without a second biller call, replay after the window throws
`IdempotencyExpiredException` without holding or calling the biller, same key
with a different request is rejected, a rejected payment leaves the inquiry
`ACTIVE`. It also covers the callback: success captures once, failure refunds
once, a duplicate callback is ignored, contradictions are rejected.
`PaymentPropertiesTest` pins the `24h` default, `PaymentTest` pins the derived
expiry, and `PaymentControllerTest` proves the 409 response. The
`PaymentServiceImplTest` callback cases also assert the `callback_log` row
(APPLIED, DUPLICATE_IGNORED, REJECTED), `PaymentNotificationListenerTest`
covers the `PAYMENT_UNKNOWN` notification, and the concurrency test proves that
two parallel attempts create exactly two stored payments (one `COMPLETED`, one
`REJECTED`) and never spend more than the wallet holds.
