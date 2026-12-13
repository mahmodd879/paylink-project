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
| `BillerPort` | `inquire`, `pay`, `queryStatus` | Mahmoud's adapter | `FakeBillerPort`, `SimulatedBillerPort` |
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
`PaymentConfigurationTest` proves that a real bean replaces the simulated one.
The fake contract tests (`FakeBillerPortTest`, `FakeWalletPortTest`,
`FakeFeePortTest`, `FakeFraudPortTest`) pin the behaviour the payment flow
relies on. `WalletServiceAdapterTest` checks the mapping and delegation.
