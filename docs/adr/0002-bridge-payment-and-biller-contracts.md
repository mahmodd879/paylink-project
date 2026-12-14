# ADR 0002: Bridge the Payment Port to the Biller Module Instead of Sharing DTOs

**Status:** Accepted
**Date:** 2026-12-13
**Owners:** Payment Processing (Member 2 - Mariam) with the biller module
(Mahmoud)

## Context

The payment module was built first and declared its own outbound contract,
`payment.port.BillerPort`, with `BillInquiryCommand`, `BillInquiryResult`,
`BillPaymentCommand`, `BillPaymentResult` and the statuses
`SUCCESS / REFUSED / UNKNOWN / ERROR`.

The biller module was built in parallel and declares a different contract,
`biller.BillerAdapter`, with `BillerCode`, `BillerPaymentRequest`,
`BillerPaymentResult` and `SUCCEEDED / PENDING / FAILED / TIMEOUT`. Both
contracts are already pushed, used by tests and wire the HTTP clients.

`main` now contains three real adapters (ElectroCo, AquaCo, TopUpNet) plus mock
servers on ports 8081-8083. The payment flow must use them, but neither module
should have to rewrite its own contract.

## Decision

Add one class in the payment module, `PaymentBillerPortAdapter`, that implements
`BillerPort` and delegates to `BillerAdapterRegistry`.

Rules encoded in the bridge:

- `ELECTRO -> ELECTROCO`, `AQUA -> AQUACO`, `TOPUPNET -> TOPUPNET`; `NETCO` has
  no adapter, so it fails with `UnknownBillerServiceException` (HTTP 404).
- The subscriber account is read from the field that belongs to the biller
  (`meterNumber`, `customerNumber`, `mobileNumber`); a missing value is
  `InvalidBillerInputException` (HTTP 400) before the biller is called.
- `SUCCEEDED -> SUCCESS`, `PENDING -> UNKNOWN`, `FAILED -> REFUSED`,
  `TIMEOUT / network failure -> BillerTimeoutException` (the payment becomes
  `UNKNOWN` and keeps the hold).
- A status question is a `BillStatusQuery(billerCode, paymentReference)`.
  `BillStatusQuery` replaces `queryStatus(String)` because one string cannot
  select a biller.
- `bill_inquiry.biller_code` (V13) stores the biller at inquiry time so the
  retry job can route the question back to the same adapter.
- The retry asks by `payment.getReference()` (the client transaction reference
  that was sent to the biller), not by the inquiry's provider reference.

The runtime choice is explicit:

```properties
paylink.payment.biller=simulated   # default: deterministic demo, no servers
paylink.payment.biller=real        # the bridge to the biller adapters
```

The default stays `simulated` on purpose: Mahmoud's `BillerConfiguration` is
unconditional, so an automatic `@ConditionalOnMissingBean` swap would make the
database-free tests and the recorded demo depend on three mock servers.

## Consequences

Positive:

- No DTO leaks between modules; each team keeps its vocabulary and tests.
- Money-safe mapping: a timeout can never be turned into a refusal.
- The real integration is demonstrable with `docker-compose` and the mock
  billers, while the failure demo stays self-contained.

Negative:

- One more mapping class to maintain when either contract changes.
- Two names for the same concept (`UNKNOWN` vs `PENDING`, `REFUSED` vs
  `FAILED`), documented in the pattern note.
- The demo and the real run use different code paths; both are covered by
  tests (`PaymentBillerPortAdapterTest`, `PaymentConfigurationTest`).

## Alternatives considered

1. **Replace the payment port with `BillerAdapter`.** Rejected: it would leak
   biller transport types into the payment domain and break the existing tests
   and fake.
2. **Change the biller module to the payment DTOs.** Rejected: that module is
   already merged into `main` and owns its own HTTP protocol types.
3. **Keep `queryStatus(String)` and encode the biller in the string.**
   Rejected: stringly-typed, fragile, and impossible to validate.
