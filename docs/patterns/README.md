# Pattern Notes and Folder Map

This folder holds the pattern notes for PayLink Phase 2. Each note follows the
same shape:

**Problem → Before code → Pattern applied → AI prompt → AI answer → Critique →
Final code → Tests → Folders**

The single table below is the canonical **Pattern → Folders** map for the
report. The five required patterns are Observer, State, Command, Adapter and
Factory. Strategy and Chain of Responsibility are also used in the code; they
are extra and not required for the 5-pattern minimum.

## Pattern → Folders

| Pattern | Note | Used for | Folders / key files |
|---|---|---|---|
| **Adapter** | [`adapter-factory.md`](adapter-factory.md) | Hiding biller protocols and connecting payment ports to real modules | `src/main/java/com/paylink/paylink/biller/` (`BillerAdapter.java`, `ElectroCoAdapter.java`, `ElectroCoV2Adapter.java`, `AquaCoAdapter.java`, `TopUpNetAdapter.java`, `FiberNetAdapter.java`); `src/main/java/com/paylink/paylink/payment/adapter/` (`PaymentBillerPortAdapter.java`, `WalletServiceAdapter.java`, `PaymentReconciliationAdapter.java`); `mock-billers/` (provider mocks) |
| **Factory** | [`adapter-factory.md`](adapter-factory.md) | Selecting the adapter by biller code | `src/main/java/com/paylink/paylink/biller/BillerAdapterRegistry.java`; `BillerConfiguration.java`; `BillerCode.java` |
| **Command** | [`command-biller-calls.md`](command-biller-calls.md) | One immutable object per biller inquiry, payment and status query | `src/main/java/com/paylink/paylink/payment/port/` (`BillInquiryCommand.java`, `BillPaymentCommand.java`, `BillStatusQuery.java`, `BillerPort.java`); `src/main/java/com/paylink/paylink/payment/PaymentRequest.java`; `src/main/java/com/paylink/paylink/payment/adapter/PaymentBillerPortAdapter.java`; `.../adapter/simulated/SimulatedBillerPort.java` |
| **State** | [`state-payment-lifecycle.md`](state-payment-lifecycle.md) | Payment life cycle: allowed transitions and final states | `src/main/java/com/paylink/paylink/payment/PaymentState.java`; `PaymentStateMachine.java`; `Payment.java`; `InvalidPaymentTransitionException.java` |
| **Observer** | [`../observer-pattern-note.md`](../observer-pattern-note.md) | Notifying the customer only after a payment outcome commits | `src/main/java/com/paylink/paylink/events/` (`PaymentCompleted.java`, `PaymentFailed.java`, `PaymentUnknown.java`); `src/main/java/com/paylink/paylink/notification/` (`PaymentNotificationListener.java`, `NotificationDispatcher.java`, `NotificationProvider.java`, `NotificationTemplates.java`); publishers in `payment/PaymentServiceImpl.java` and `payment/PaymentRetryServiceImpl.java` |
| **Strategy** (extra) | — (no separate note; code and tests in `fees/`) | Choosing the fee calculation for each biller and commission rate | `src/main/java/com/paylink/paylink/fees/` (`FeeStrategy.java`, `FixedFeeStrategy.java`, `PercentageFeeStrategy.java`, `TieredFeeStrategy.java`, `PromotionFeeStrategy.java`, `FeeService.java`); settings in `V100__create_system_setting.sql` |
| **Chain of Responsibility** (extra) | — (no separate note in this branch; code and tests in `fraud/`) | Running fraud checks in order and failing closed | `src/main/java/com/paylink/paylink/fraud/` (`FraudRule.java`, `SingleAmountRule.java`, `BlockedAccountRule.java`, `DailyLimitRule.java`, `VelocityRule.java`, `FraudService.java`) |
| Ports & Adapters (supporting) | [`ports-and-adapters.md`](ports-and-adapters.md) | Payment module depends on ports and simulated/real adapters | `src/main/java/com/paylink/paylink/payment/port/`; `src/main/java/com/paylink/paylink/payment/adapter/`; `.../adapter/simulated/` |
| Idempotent Consumer (supporting) | [`idempotent-payment.md`](idempotent-payment.md) | Replaying the same payment request safely for 24 hours | `src/main/java/com/paylink/paylink/payment/PaymentServiceImpl.java`; `Payment.java`; `PaymentProperties.java`; `src/main/java/com/paylink/paylink/api/PaymentController.java`; `V10__create_payment_tables.sql` |

## Notes in this folder

- [`adapter-factory.md`](adapter-factory.md) — Adapter + Factory (biller
  integration)
- [`command-biller-calls.md`](command-biller-calls.md) — Command (biller calls)
- [`idempotent-payment.md`](idempotent-payment.md) — Idempotent Consumer
  (supporting pattern, FR-10)
- [`ports-and-adapters.md`](ports-and-adapters.md) — Ports and Adapters
  (supporting pattern)
- [`state-payment-lifecycle.md`](state-payment-lifecycle.md) — State (payment
  life cycle)
- [`../observer-pattern-note.md`](../observer-pattern-note.md) — Observer
  (notifications, FR-22 / FR-23)
