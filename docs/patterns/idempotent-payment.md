# Pattern Note: Idempotent Payment Requests (FR-10)

## Problem

A customer presses "Pay", the network drops the response and the client retries.
Without protection the customer is charged twice, two holds are created and the
biller receives two instructions. The same happens when a mobile app retries a
timeout automatically.

## Before code

```java
// Retry = second payment: the server did not remember the first request.
Payment payment = new Payment(...);
UUID holdId = wallet.hold(walletId, total);
biller.pay(...);
paymentRepository.save(payment);
```

## Pattern applied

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

## AI prompt

- **Role:** Payment Processing developer implementing FR-10 (idempotent payment)
  and Q-09 (24-hour retention).
- **Context:** `payment` row already stores `idempotency_key` and
  `request_hash` with `UNIQUE (customer_id, idempotency_key)`; the payment
  endpoint receives the `Idempotency-Key` header; a duplicate request may
  arrive while the first is in progress, after completion, or after 24 hours.
- **Constraints:** look up the key before any hold or biller call; replay
  inside the window returns the original payment and history with no new side
  effects; same key with different request details returns 409 and leaves the
  original unchanged; after 24 hours reject with 409 (do not reuse the key);
  use TDD; keep expiry derived from `created_at + retention` with a
  configurable `paylink.payment.idempotency-retention` (default `24h`); use the
  database unique constraint as the final guard for simultaneous requests.
- **Output shape:** service logic and request hash check, expiry test cases
  (for example 23h replay vs 25h reject), exception classes and HTTP 409
  mapping, configuration property, controller test, and an updated pattern note
  and prompt log.

## AI answer

The assistant proposed a standard Idempotent Consumer: store the key and a
request hash on the payment row, look up the key before doing any work, replay
the stored result when the hash matches, and reject a different request with
409. It also suggested a dedicated `idempotency_expires_at` column with a
Flyway migration for the 24-hour rule.

## Critique

- **Expiry column rejected:** `idempotency_expires_at` would duplicate
  `payment.created_at`, need a backfill for existing payments and could drift.
  The chosen rule is derived: `payment.created_at + idempotency-retention
  (24h)`, so there is one source of truth and no new migration.
- **Check expiry before the hash:** an expired key is expired even for the
  original request; this keeps the semantics simple and prevents an old key
  from replaying months later.
- **After expiry, reject instead of reuse:** returning the old payment would
  confuse a legitimate new payment, and silently reusing the key would make the
  financial trail ambiguous. HTTP 409 tells the client to start a new inquiry
  with a new key.
- **Database constraint stays:** an application-only check would race. The
  unique index `(customer_id, idempotency_key)` is the final guard, and the
  concurrency test proves two parallel attempts store one `COMPLETED` and one
  `REJECTED` payment without overspending.
- **Inquiry marked USED after hold:** a rejected payment (insufficient funds,
  fraud, expired inquiry) leaves the inquiry `ACTIVE` so the customer can retry.

## Final code

- `src/main/java/com/paylink/paylink/payment/PaymentServiceImpl.java` — key
  lookup, expiry check, request hash comparison, side effects.
- `.../payment/Payment.java` — `idempotencyExpiresAt()` derived from
  `createdAt + retention`.
- `.../payment/PaymentProperties.java`, `application.properties` —
  `paylink.payment.idempotency-retention=24h` and
  `paylink.payment.inquiry-validity=5m`.
- `.../payment/IdempotencyExpiredException.java`,
  `IdempotencyConflictException.java` — mapped to HTTP 409.
- `.../api/PaymentController.java` — requires `Idempotency-Key` and maps errors.
- `src/main/resources/db/migration/V10__create_payment_tables.sql` — unique
  `(customer_id, idempotency_key)` and `request_hash`.
- Later callback work (`V14`, `V15`) kept the same key row and added
  `callback_log` and the `PAYMENT_UNKNOWN` notification type.

## Tests

`PaymentServiceImplTest`: replay inside the window returns the same payment
without a second biller call, replay after the window throws
`IdempotencyExpiredException` without holding or calling the biller, same key
with a different request is rejected, and a rejected payment leaves the inquiry
`ACTIVE`. It also covers the callback rules: success captures once, failure
refunds once, duplicates are ignored, contradictions are rejected.
`PaymentPropertiesTest` pins the `24h` default, `PaymentTest` pins the derived
expiry, `PaymentControllerTest` proves the 409 response, and
`ConcurrentPaymentTest` proves the concurrency guarantee.

## Folders

See the single mapping table in [`docs/patterns/README.md`](README.md)
(supporting row: Idempotent Consumer).
