# Pattern Note: Command Pattern for Biller Calls (FR-8, FR-9)

## Problem
The biller is an external system with its own request shape. The payment flow
must:

1. build one complete, immutable instruction;
2. send exactly that instruction, also when a retry asks for the status later;
3. keep the domain independent of the biller's JSON/SOAP details.

Passing many parameters through the service and adapter layers makes it easy
to send a different amount or a different reference after a retry.

## Solution: Command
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

`BillStatusQuery` is a command with two fields because a status question needs
both: the biller code selects the adapter, and the payment reference is the
client transaction reference the biller already knows. The biller code is
stored on the inquiry (V13); the payment reference is `PAY-...` from the
payment row.

## Why this shape
- On the debit, the biller receives the same subscriber account and amount that
  the inquiry produced, also after a restart, because the command is built from
  the stored `BillInquiry`.
- On the status check, the query is rebuilt from the stored payment and its
  inquiry, so a retry asks the same biller about the same client reference.
- The idempotency request hash is computed from the request fields; a command
  object gives that hash a stable, explicit input.
- Tests can assert the exact command the service produced through
  `FakeBillerPort.payments()`.

## Difference from the classic GoF Command
The classic pattern adds `execute()` and often `undo()`. Here the command is a
message, not an object that knows how to execute itself: the port method is the
receiver. This keeps the domain free of provider code and is the usual shape
for a hexagonal architecture. There is no undo, because a bill payment is
compensated by a refund, not by undoing the command.

## Trade-offs
- One extra record per call and a small mapping in the adapter.
- The command records are shared with the biller team, so changing a field is a
  contract change; the biller mapping is documented in
  `docs/adr/0002-bridge-payment-and-biller-contracts.md`, and the fee/fraud
  pack stays in `docs/contracts/fee-fraud-port-contract.md`.

## Tests
`PaymentServiceImplTest` asserts the command content (reference, amount,
biller) for success, refusal and timeout. `PaymentRetryServiceImplTest` asserts
the `BillStatusQuery` carries the stored biller code and the payment reference.
`PaymentBillerPortAdapterTest` proves the bridge maps every command to
Mahmoud's request types, and `SimulatedBillerPortTest` proves the simulated
receiver behaves deterministically for the same command.
