# Pattern Note: Ports and Adapters in Payment Processing

## Problem
Payment Processing needs a wallet, a biller, a fee rule and a fraud check. The
wallet belongs to Hafsa, the biller and catalog to Mahmoud, the fee and fraud
rules to Nada. The payment module must be testable and demoable before those
modules exist, and must not be rewritten when they arrive.

## Solution: Ports and Adapters (hexagonal)
The payment module declares what it needs as small interfaces (ports) and
depends only on those:

| Port | Method(s) | Real adapter | Test double |
|---|---|---|---|
| `WalletPort` | `hold`, `capture`, `release`, `getBalances`, `creditCommission` | `WalletServiceAdapter` -> Hafsa's `WalletService` | `FakeWalletPort` |
| `BillerPort` | `inquire`, `pay`, `queryStatus` | `PaymentBillerPortAdapter` -> Mahmoud's `BillerAdapterRegistry` | `FakeBillerPort`, `SimulatedBillerPort` |
| `BillerCatalogPort` | `resolveService` | Nada's catalog | `FakeBillerCatalogPort`, `SimulatedBillerCatalogPort` |
| `FeePort` | `calculateFee`, `commission` | Nada's fee strategy | `FakeFeePort`, `SimulatedFeePort` |
| `FraudPort` | `check` | Nada's chain of responsibility | `FakeFraudPort`, `SimulatedFraudPort` |

The dependency rule points inward: `PaymentServiceImpl` imports the ports and
never the wallet/account/catalog entities. The adapters are the only classes
that know both sides.

## Replacing the demo adapters
`SimulatedAdaptersConfiguration` declares each demo adapter with
`@ConditionalOnMissingBean`. As soon as a real bean of the same type exists in
the application context, the demo bean backs off automatically. No payment code
changes, and the same tests keep running against the fakes.

The biller is the exception: Mahmoud's `BillerConfiguration` always creates the
adapters, so the payment module chooses explicitly between the two
implementations:

```properties
# self-contained demo and tests (default)
paylink.payment.biller=simulated

# the bridge to Mahmoud's adapters and the mock servers
paylink.payment.biller=real
```

## The bridge: two contracts, one adapter
The payment module and the biller module never share DTOs. The bridge is the
only class that knows both sides:

| Payment port | Biller adapter | Translation |
|---|---|---|
| `BillerKey("ELECTRO", ...)` | `BillerCode.ELECTROCO` | `ELECTRO -> ELECTROCO`, `AQUA -> AQUACO`, `TOPUPNET -> TOPUPNET`; `NETCO` has no adapter yet |
| `inputFields.meterNumber` / `customerNumber` / `mobileNumber` | `inquire(subscriberAccount)` | pick the field that belongs to the biller |
| `BillPaymentCommand` | `BillerPaymentRequest` | `providerReference` is the subscriber account, `paymentReference` is our `PAY-...` |
| `SUCCEEDED` | `BillPaymentStatus.SUCCESS` | biller transaction id becomes the provider reference |
| `PENDING` | `BillPaymentStatus.UNKNOWN` | the hold stays reserved |
| `FAILED` | `BillPaymentStatus.REFUSED` | the biller message is stored as the failure reason |
| `TIMEOUT` / `ResourceAccessException` | `BillerTimeoutException` | the payment becomes `UNKNOWN`, never `REFUSED` |
| `BillStatusQuery(billerCode, paymentReference)` | `queryStatus(paymentReference)` | the biller code picks the adapter; the payment reference is the client transaction reference |

The status query carries both values because the payment reference alone
cannot select a biller. That is why `bill_inquiry` now stores `biller_code`
(V13) and the retry job asks by `payment.getReference()`.

## Why this shape
- Parallel teams: the payment flow was complete and tested while the wallet,
  biller and fee modules were still being written.
- Contract tests: each fake has its own tests, so a contract change shows up
  before integration.
- Swappable in the demo: the simulated biller supports `demo=REFUSE` and
  `demo=UNKNOWN` to show a refund and a timeout without external servers.

## Trade-offs
- Mapping between port DTOs and module DTOs (`WalletServiceAdapter` converts
  `WalletBalances`), which is a few extra lines.
- A port method can be used by only one module; adding a method is a contract
  change and must be communicated (see the Nada contract pack).
- `WalletPort.creditCommission` needs `WalletService.findWalletId`; this was
  added as a coordination point with Hafsa, and the adapter encapsulates it.

## Tests
`PaymentConfigurationTest` proves that a real bean replaces the simulated one
and that `paylink.payment.biller=real` wires the bridge. The fake contract tests
(`FakeBillerPortTest`, `FakeWalletPortTest`, `FakeFeePortTest`,
`FakeFraudPortTest`) pin the behaviour the payment flow relies on.
`WalletServiceAdapterTest` checks the mapping and delegation, and
`PaymentBillerPortAdapterTest` covers every row of the bridge table, including
the timeout-is-not-a-refusal rule.
