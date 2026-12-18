# Pattern Note: Ports and Adapters in Payment Processing

## Problem

Payment Processing needs a wallet, a biller, a fee rule and a fraud check. The
wallet belongs to Hafsa, the biller and catalog to Mahmoud, the fee and fraud
rules to Nada. The payment module must be testable and demoable before those
modules exist, and must not be rewritten when they arrive.

## Before code

```java
// Payment directly used another module's repository and HTTP client.
Wallet wallet = walletRepository.findById(walletId).orElseThrow();
RestClient electro = RestClient.builder().baseUrl(electroUrl).build();
electro.post().uri("/pay").body(request).retrieve();
// Every test needed PostgreSQL and a running biller.
```

## Pattern applied

The payment module declares what it needs as small interfaces (ports) and
depends only on those:

| Port | Method(s) | Real adapter | Test double |
|---|---|---|---|
| `WalletPort` | `hold`, `capture`, `release`, `getBalances`, `creditCommission` | `WalletServiceAdapter` -> Hafsa's `WalletService` | `FakeWalletPort` |
| `BillerPort` | `inquire`, `pay`, `queryStatus` | `PaymentBillerPortAdapter` -> Mahmoud's `BillerAdapterRegistry` | `FakeBillerPort`, `SimulatedBillerPort` |
| `BillerCatalogPort` | `resolveService` | `SimulatedBillerCatalogPort` (demo) / catalog implementation | `FakeBillerCatalogPort` |
| `FeePort` | `calculateFee`, `commission` | Nada's `FeeService` | `FakeFeePort`, `SimulatedFeePort` |
| `FraudPort` | `check` | Nada's `FraudService` | `FakeFraudPort`, `SimulatedFraudPort` |

The dependency rule points inward: `PaymentServiceImpl` imports the ports and
never the wallet/account/catalog entities. The adapters are the only classes
that know both sides.

## AI prompt

- **Role:** Java / Spring Boot developer designing the payment module before
  the other modules are finished.
- **Context:** payment needs wallet, biller, catalog, fee and fraud functions;
  those modules are owned by other members and will arrive later; the project
  needs fast unit tests and a deterministic demo with no external servers.
- **Constraints:** payment depends only on ports it owns; ports speak payment
  terms and simple DTOs; no entity or DTO leaks across module boundaries; the
  real adapters translate to the other module's contract; simulated adapters
  are used by default and must back off automatically when a real bean exists;
  keep the biller choice explicit so tests stay deterministic.
- **Output shape:** small port interfaces with records, real adapters,
  simulated adapters in `SimulatedAdaptersConfiguration`, fake ports for tests,
  contract tests for every fake, and a mapping table for the biller bridge.

## AI answer

The assistant proposed the port list above with one adapter per real module,
`SimulatedAdaptersConfiguration` using `@ConditionalOnMissingBean` for every
simulated adapter, and a `PaymentConfiguration` that builds the payment
services from ports. For the biller it first suggested replacing the payment
`BillerPort` result types with the biller module types.

## Critique

- **Biller is the exception:** `BillerConfiguration` always creates the real
  adapters, so a conditional simulated bean cannot reliably replace them. The
  payment module therefore chooses explicitly with
  `paylink.payment.biller=simulated|real`; `simulated` stays the default for
  tests and the recorded demo.
- **Bridge instead of shared DTOs:** rejected replacing the payment port with
  `BillerAdapter`. Both contracts were already merged and tested. One
  `PaymentBillerPortAdapter` translates between them (ADR 0002).
- **Safe mappings:** the bridge maps `SUCCEEDED -> SUCCESS`,
  `PENDING -> UNKNOWN`, `FAILED -> REFUSED`, and timeout/network errors to a
  timeout exception so the payment becomes `UNKNOWN` and never `REFUSED`.
- **Status query:** `queryStatus(String)` was changed to
  `BillStatusQuery(billerCode, paymentReference)` because one string cannot
  select the biller; `bill_inquiry.biller_code` (V13) stores the biller at
  inquiry time.
- **Commission needs a lookup:** `WalletPort.creditCommission` required
  `WalletService.findWalletId`, added as a coordination point with Hafsa and
  hidden inside `WalletServiceAdapter`.
- **Contract tests:** every fake has its own tests, so a contract change shows
  up before integration.

## Final code

- `src/main/java/com/paylink/paylink/payment/port/` — `WalletPort`,
  `BillerPort`, `BillerCatalogPort`, `FeePort`, `FraudPort` and their records
  (`BillInquiryCommand`, `BillPaymentCommand`, `BillStatusQuery`,
  `BillPaymentResult`, `FeeBreakdown`, `FraudCheckRequest`, `FraudDecision`,
  ...).
- `.../payment/adapter/WalletServiceAdapter.java` — maps wallet balances and
  calls `WalletService`.
- `.../payment/adapter/PaymentBillerPortAdapter.java` — bridge to
  `BillerAdapterRegistry` with aliases (`ELECTRO -> ELECTROCO`,
  `AQUA -> AQUACO`, `TOPUPNET -> TOPUPNET`) and per-biller bulkhead.
- `.../payment/adapter/PaymentReconciliationAdapter.java` — implements
  `PaymentReconciliationPort` for the reconciliation module.
- `.../payment/adapter/simulated/SimulatedAdaptersConfiguration.java` —
  conditional simulated `BillerPort`, `BillerCatalogPort`, `FeePort`,
  `FraudPort`; `SimulatedBillerPort` supports `demo=REFUSE` / `demo=UNKNOWN`.
- `.../payment/PaymentConfiguration.java` — wires ports, subjects and policies
  from the available beans.

## Tests

`PaymentConfigurationTest` proves a real bean replaces the simulated one and
that `paylink.payment.biller=real` wires the bridge. The fake contract tests
(`FakeBillerPortTest`, `FakeWalletPortTest`, `FakeFeePortTest`,
`FakeFraudPortTest`) pin the behaviour the payment flow relies on.
`WalletServiceAdapterTest` checks the mapping and delegation, and
`PaymentBillerPortAdapterTest` covers every row of the bridge table, including
the timeout-is-not-a-refusal rule. `PaymentBillerPortAdapterBulkheadTest`
covers the per-biller isolation.

## Folders

See the single mapping table in [`docs/patterns/README.md`](README.md)
(supporting row: Ports & Adapters).
