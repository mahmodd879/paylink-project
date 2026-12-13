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
| `PaymentRequest(customerId, walletId, agentId, inquiryId, biller, idempotencyKey)` | `payment` | `PaymentService.pay` |

The records validate themselves in their compact constructors (for example a
payment amount must be positive), and `BillerKey` is a value object shared by
the catalog and the biller port.

The adapter (`BillerServiceAdapter` / Mahmoud's real adapter) translates the
command into the provider call. The payment service never sees provider fields,
and the provider never sees the domain entities.

## Why this shape
- The biller receives the same `providerReference` and `amount` that the
  inquiry produced, also after a restart, because the command is built from the
  stored `BillInquiry`.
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
  contract change; this is why the port contract is documented in
  `docs/contracts/fee-fraud-port-contract.md` and the pack sent to the other
  members.

## Tests
`PaymentServiceImplTest` asserts the command content (reference, amount,
biller) for success, refusal and timeout. `SimulatedBillerPortTest` proves the
simulated receiver behaves deterministically for the same command.
