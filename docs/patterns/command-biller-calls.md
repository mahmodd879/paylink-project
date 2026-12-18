# Pattern Note: Command Pattern for Biller Calls (FR-8, FR-9)

## Problem

The biller is an external system with its own request shape. The payment flow
must:

1. build one complete, immutable instruction;
2. send exactly that instruction, also when a retry asks for the status later;
3. keep the domain independent of the biller's JSON/SOAP details.

Passing many parameters through the service and adapter layers makes it easy
to send a different amount or a different reference after a retry.

## Before code

```java
// Many parameters, easy to mix up or change between calls.
billerPort.pay(providerReference, biller, amount, paymentReference);
billerPort.queryStatus(billerReference); // a single string cannot select a biller
```

## Pattern applied

Each action is an immutable command object that carries everything the
receiver needs:

| Command | Where | Sent to |
|---|---|---|
| `BillInquiryCommand(biller, inputFields)` | `payment/port` | `BillerPort.inquire` |
| `BillPaymentCommand(providerReference, biller, amount, paymentReference)` | `payment/port` | `BillerPort.pay` |
| `BillStatusQuery(billerCode, paymentReference)` | `payment/port` | `BillerPort.queryStatus` |
| `PaymentRequest(customerId, walletId, agentId, inquiryId, biller, idempotencyKey)` | `payment` | `PaymentService.pay` |

The records validate themselves in their compact constructors (for example a
payment amount must be positive), and `BillerKey` is a value object shared by
the catalog and the biller port.

The adapter (`PaymentBillerPortAdapter`, or `SimulatedBillerPort` in the demo)
translates the command into the provider call. The payment service never sees
provider fields, and the provider never sees the domain entities.

`BillStatusQuery` has two fields because a status question needs both: the
biller code selects the adapter, and the payment reference is the client
transaction reference the biller already knows. The biller code is stored on
the inquiry (V13); the payment reference is `PAY-...` from the payment row.

## AI prompt

- **Role:** Java developer designing the biller boundary for the payment module.
- **Context:** payment declares `payment.port.BillerPort`; biller integration
  exposes `BillerAdapterRegistry`; the same payment may be sent once and then
  re-queried after a timeout; the system must stay testable without real
  billers.
- **Constraints:** each call must be one immutable object with a clear type;
  validate values in the command constructor; keep provider JSON/SOAP fields
  out of the payment package; the status query must carry both the biller and
  the payment reference; no `undo()` is needed.
- **Output shape:** immutable command records in `payment/port` and `payment`,
  updated `BillerPort` methods, mapping in the adapter, tests that assert the
  exact command sent.

## AI answer

The assistant produced immutable command records, one per biller action, plus
`PaymentRequest` for the payment endpoint. The adapter translates each record
into the biller request, and the fake/simulated port records the commands it
receives so tests can assert them.

## Critique

- **Status query needed two fields:** the first sketch used `queryStatus(String)`
  like the classic example. That cannot select between ElectroCo, AquaCo and
  TopUpNet, and it passed the inquiry provider reference instead of the client
  payment reference. It was replaced by
  `BillStatusQuery(billerCode, paymentReference)` and V13 adds
  `bill_inquiry.biller_code` so the retry job can rebuild the query from stored
  data.
- **No `execute()` / `undo()`:** the classic GoF Command object runs itself.
  Here the command is a message and the port method is the receiver. This keeps
  domain code free of provider code. There is no undo because a bill payment is
  corrected by a refund, not by undoing a command.
- **Validation in constructors:** compact constructors reject invalid values
  (for example a non-positive amount), so an invalid command cannot be created.
- **Stable idempotency hash:** the idempotency request hash is computed from
  the explicit request fields rather than from loosely named parameters.

## Final code

- `src/main/java/com/paylink/paylink/payment/port/BillInquiryCommand.java`
- `.../payment/port/BillPaymentCommand.java`
- `.../payment/port/BillStatusQuery.java`
- `.../payment/port/BillerPort.java`
- `.../payment/PaymentRequest.java`
- `.../payment/adapter/PaymentBillerPortAdapter.java` — translates each command
  to `BillerAdapter` and maps the result back.
- `.../payment/adapter/simulated/SimulatedBillerPort.java` — deterministic
  demo receiver.

## Tests

`PaymentServiceImplTest` asserts the command content (reference, amount,
biller) for success, refusal and timeout. `PaymentRetryServiceImplTest` asserts
the `BillStatusQuery` carries the stored biller code and the payment reference.
`PaymentBillerPortAdapterTest` proves the bridge maps every command to the
biller request types, and `SimulatedBillerPortTest` proves the simulated
receiver behaves deterministically for the same command.

## Folders

See the single mapping table in [`docs/patterns/README.md`](README.md)
(row: Command).
