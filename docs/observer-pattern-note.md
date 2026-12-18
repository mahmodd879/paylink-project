# Pattern Note: Observer Pattern in Notifications (FR-22, FR-23)

## Problem

When a payment completes or fails, the customer must be notified by SMS,
email and push. Payment Processing must not depend on notifications: a slow or
broken provider must never change a payment outcome (hard case #5).

## Before code

```java
// Payment called notification code inside the payment transaction.
@Transactional
public PaymentView pay(PaymentRequest request) {
    // ... hold, biller call, capture ...
    notificationService.sendSms(customerId, message); // slow or failing
    notificationService.sendEmail(customerId, message);
    // a failure here would roll back or delay the payment result
    return view;
}
```

## Pattern applied

| Role | In PayLink |
|---|---|
| Subject | Payment Processing, through Spring's `ApplicationEventPublisher` |
| Event | `PaymentCompleted`, `PaymentFailed`, `PaymentUnknown` (package `events`, shared contract) |
| Observer | `PaymentNotificationListener` |
| Worker | `NotificationDispatcher` (one `NotificationProvider` per channel) |

Payment Processing only calls `publisher.publishEvent(...)`. It does not import
anything from the `notification` package.

### Publisher side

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

The amount in the events is the amount the customer paid (`totalAmount`: bill
plus fee).

### Observer side

- `PaymentNotificationListener` handles all three events with
  `@TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)`.
- `NotificationDispatcher` takes each channel independently, creates/looks up
  the `notification` row for `(payment_id, notification_type, channel)`, calls
  the matching `NotificationProvider` and retries up to the configured limit.
- `NotificationTemplates` builds the message text; `MockNotificationProvider`
  simulates each channel and can be told to fail in tests.

## AI prompt

- **Role:** Spring Boot developer implementing notifications for payment events.
- **Context:** payment outcomes `PaymentCompleted`, `PaymentFailed` and
  `PaymentUnknown`; three channels SMS, email and push; a provider may be slow
  or fail; the notification table must prevent duplicate sends; FR-23 asks for
  retries.
- **Constraints:** payment must not import notification classes and a
  notification failure must never change or roll back a payment; listener must
  run only after the payment commits; each channel independent; store every
  attempt/status; retry up to a configurable limit then mark `UNDELIVERED`;
  duplicate events must notify once using a database unique key; keep the
  provider behind an interface so tests can inject failures.
- **Output shape:** shared event records, listener, dispatcher, provider
  interface + mock providers, notification entity/repository, templates,
  Flyway migration, properties, integration and listener tests.

## AI answer

The assistant proposed Spring application events for the three outcomes, a
listener annotated with a plain `@EventListener`, a dispatcher creating one
`notification` row per channel, and a retry loop calling a
`NotificationProvider` mock. It also proposed a unique key on
`(payment_id, notification_type, channel)` to stop duplicates.

## Critique

- **After commit, not during:** a plain `@EventListener` runs before the
  payment transaction commits. It was changed to
  `@TransactionalEventListener(AFTER_COMMIT, fallbackExecution = true)` so the
  customer is never told about a rolled-back outcome, and a notification error
  cannot undo the payment.
- **Own transaction:** `NotificationDispatcher` uses
  `Propagation.REQUIRES_NEW`; after the payment commits, its writes need their
  own transaction.
- **Independent channels:** each channel has its own row and try/catch. If SMS
  is down, email and push are still delivered; SMS gets up to
  `1 + maxRetries` attempts and is then marked `UNDELIVERED` with the last
  error. Limits are configurable (`paylink.notification.max-retries`,
  `retry-delay-ms`).
- **Duplicate protection:** `UNIQUE (payment_id, notification_type, channel)`
  plus an existence check, so a duplicate event (or a later broker redelivery)
  notifies once. `PaymentNotificationListenerTest` proves listener exceptions
  are swallowed.
- **Extended later:** when the payment team added `PaymentUnknown`, the event
  and `NotificationType.PAYMENT_UNKNOWN` were added with the notification
  owner's approval and V15 updated the check constraint.
- **Accepted trade-off:** in-process events are lost if the JVM crashes between
  commit and listener execution. Each notification is stored in the
  `notification` table with retries; a broker consumer is the planned fix.

## Final code

- `src/main/java/com/paylink/paylink/events/PaymentCompleted.java`,
  `PaymentFailed.java`, `PaymentUnknown.java` — shared event records.
- `src/main/java/com/paylink/paylink/payment/PaymentServiceImpl.java`,
  `PaymentRetryServiceImpl.java` — publish events only on conclusive outcomes
  or the first `UNKNOWN`.
- `src/main/java/com/paylink/paylink/notification/PaymentNotificationListener.java`
  — after-commit observer for all three events.
- `.../notification/NotificationDispatcher.java` — `REQUIRES_NEW` transaction,
  independent channels, retries, `UNIQUE` guard.
- `.../notification/NotificationProvider.java`, `MockNotificationProvider.java`,
  `NotificationProvidersConfig.java` — channel abstraction.
- `.../notification/Notification.java`, `NotificationRepository.java`,
  `NotificationType.java`, `NotificationStatus.java`, `NotificationChannel.java`,
  `NotificationProperties.java`, `NotificationTemplates.java`.
- `src/main/resources/db/migration/V8__create_notification.sql`,
  `V15__allow_payment_unknown_notification.sql` — table and check constraint.

## Tests

`NotificationIntegrationTest`: all three channels delivered, failure message
contains the reason, SMS down gives 4 attempts then `UNDELIVERED` while the
other channels are delivered, temporary failure delivered on retry 3, one
failing channel does not stop the others, duplicate event notifies once.
`PaymentNotificationListenerTest` proves the listener forwards all three event
types and swallows a dispatcher failure. `PaymentServiceImplTest` and
`PaymentRetryServiceImplTest` use `RecordingEventPublisher` to cover success,
refusal, timeout, rejection and replay.

## Folders

See the single mapping table in [`docs/patterns/README.md`](patterns/README.md)
(row: Observer).
