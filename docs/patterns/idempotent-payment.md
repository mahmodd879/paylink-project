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
2. If a payment exists, compare the SHA-256 hash of the request with the stored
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

## Known limitation
Q-09 proposes keeping keys for 24 hours. The current implementation keeps them
for the lifetime of the payment row (no expiry job yet). This is recorded as an
open point for Phase 3; it does not affect correctness, only storage growth and
the ability to reuse a key after a long time.

## Tests
`PaymentServiceImplTest`: replay returns the same payment without a second
biller call, same key with a different request is rejected, a rejected payment
leaves the inquiry `ACTIVE`. The concurrency test proves that two parallel
attempts create exactly two stored payments (one `COMPLETED`, one `REJECTED`)
and never spend more than the wallet holds.
