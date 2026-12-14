# Design Note: Observer Pattern in Notifications (FR-22, FR-23)

## Problem
When a payment completes or fails, the customer must be notified by SMS,
email and push. Payment Processing must not depend on notifications:
a slow or broken provider must never change a payment outcome (hard case #5).

## Solution: Observer
| Role | In PayLink |
|---|---|
| Subject | Payment Processing, through Spring's `ApplicationEventPublisher` |
| Event | `PaymentCompleted`, `PaymentFailed`, `PaymentUnknown` (package `events`, shared contract) |
| Observer | `PaymentNotificationListener` |
| Worker | `NotificationDispatcher` (one `NotificationProvider` per channel) |

Payment Processing only calls `publisher.publishEvent(...)`. It does not
import anything from the `notification` package.

## Publisher side (implemented in Phase 2)
`PaymentServiceImpl` and `PaymentRetryServiceImpl` receive an
`ApplicationEventPublisher` through their constructors and publish:

- `PaymentCompleted` after the biller confirmed the payment and the hold was
  captured (first attempt and late retry success).
- `PaymentFailed` after a confirmed refusal, once the hold was released and the
  payment reached `REFUNDED`.
- `PaymentUnknown` the first time a payment moves to `UNKNOWN` because the
  biller did not confirm the outcome (timeout/network error). The funds stay
  held and the customer is told that the payment is still being processed. The
  retry job keeps the payment `UNKNOWN` without publishing again, and the late
  callback/retry publishes `PaymentCompleted` or `PaymentFailed`.
- **No event** when a payment is rejected before any hold (fraud, insufficient
  funds, expired inquiry) or when an idempotency key is replayed.

The amount in both events is the amount the customer paid (`totalAmount`:
bill plus fee). All publish methods document that listeners must use
`AFTER_COMMIT`, so a rolled-back payment never notifies. Tests:
`PaymentServiceImplTest` and `PaymentRetryServiceImplTest` use a
`RecordingEventPublisher` and cover success, refusal, timeout, rejection and
replay. `PaymentNotificationListenerTest` proves the listener forwards all three
event types and swallows a dispatcher failure.


## Key decisions
1. **`@TransactionalEventListener(AFTER_COMMIT)`**: a notification is sent
   only after the payment result is committed, so the customer is never told
   about an outcome that was rolled back, and a notification failure cannot
   undo a payment. `fallbackExecution = true` lets it also run when no
   transaction is active.
2. **`REQUIRES_NEW` in the dispatcher**: after the payment transaction has
   committed, our own writes need a transaction of their own.
3. **Independent channels**: each channel has its own `notification` row and
   its own try/catch. If SMS is down, email and push are still delivered.
4. **Retries (FR-23)**: up to 3 retries (4 attempts), then the row is marked
   `UNDELIVERED`. Configurable with `paylink.notification.max-retries` and
   `retry-delay-ms`.
5. **Idempotency**: `UNIQUE (payment_id, notification_type, channel)` plus a
   check before sending, so a duplicate event (broker redelivery) notifies
   once.
6. **Strategy / Port**: `NotificationProvider` is an interface with a mock
   implementation that can be told to fail; real providers plug in without
   changing the dispatcher. Same idea as `CardGateway` for top-ups.

## Trade-offs
- In-process events are lost if the application crashes between the commit
  and the listener. For this phase that is acceptable because every attempt
  is stored in the `notification` table. With the message broker (planned
  with the integration member) the same events can be published to a queue
  and the listener becomes a consumer, without changing Payment Processing.
- Retries run synchronously in the listener thread. A real deployment would
  move them to a background worker.

## Tests
`NotificationIntegrationTest`: all three channels delivered, failure message
contains the reason, SMS down gives 4 attempts then `UNDELIVERED` while the
other channels are delivered, temporary failure delivered on retry 3, one
failing channel does not stop the others, duplicate event notifies once.
