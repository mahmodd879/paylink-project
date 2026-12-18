# Adapter and Factory: Biller Integration

## Problem

PayLink talks to billers that use different protocols: ElectroCo (REST and
JSON), AquaCo (SOAP-style XML) and TopUpNet (asynchronous REST with a callback).
Without a common boundary, the payment code would branch on the biller name
everywhere, and adding a biller would touch the payment module.

## Before code

```java
// Payment code knew every biller and every protocol.
if ("ELECTRO".equals(biller)) {
    restClient.post().uri(electroUrl).body(json).retrieve();
} else if ("AQUA".equals(biller)) {
    soapClient.call(aquaXml);
} else if ("TOPUPNET".equals(biller)) {
    // accepted is not completed - wait for callback
    restClient.post().uri(topupUrl).body(json).retrieve();
}
```

## Pattern applied

- **Adapter:** `ElectroCoAdapter`, `AquaCoAdapter`, `TopUpNetAdapter`,
  `ElectroCoV2Adapter` and `FiberNetAdapter` each implement `BillerAdapter` and
  hide one protocol behind `inquire`, `pay` and `queryStatus`.
- **Factory (registry):** `BillerAdapterRegistry` selects the adapter from the
  biller code (`BillerCode`), so no other module branches on biller names.
- **Configuration:** `BillerConfiguration` creates the adapters with timeouts
  from `BillerProperties`; an `@Conditional` chooses ElectroCo v1 or v2 from
  `paylink.biller.electroco-api-version`.

## AI prompt

- **Role:** Senior Java / Spring Boot integration engineer.
- **Context:** Spring Boot app with three billers that use different protocols;
  mock servers for ElectroCo, AquaCo and TopUpNet; one `BillerAdapter` boundary
  is needed.
- **Constraints:** no `if/else` on biller names outside Biller Integration;
  `BigDecimal` for money; timeouts from configuration (connect 3s, read 10s);
  a timeout must never be treated as a refusal; TopUpNet accepted does not mean
  completed; keep each adapter independent and testable.
- **Output shape:** `BillerAdapter` interface, result types, one adapter per
  biller, `BillerAdapterRegistry` factory, `BillerProperties`, mock server
  modules, Docker Compose wiring and unit tests per adapter.

## AI answer

The assistant proposed a `BillerAdapter` interface with `inquire`, `pay` and
`queryStatus`, one adapter class per biller, a registry that maps `BillerCode`
to the adapter, and mock controllers with their own Dockerfiles. It put a
5-second read timeout in the adapter class and treated a TopUpNet "accepted"
response as a successful payment.

## Critique

- **Timeout:** moved to `paylink.biller.connect-timeout=3s` and
  `paylink.biller.read-timeout=10s` in `application.properties`. The brief asks
  for a 10-second biller timeout, and tests must be able to change it.
- **TopUpNet accepted:** kept as asynchronous. The payment module maps `PENDING`
  to `UNKNOWN` and waits for the callback or retry; accepting is not completing.
- **Timeout is not a refusal:** a timeout or network error maps to a timeout
  result and then `UNKNOWN` (hold stays), never `REFUSED`.
- **Contract replacement rejected:** replacing the payment module's result types
  with the biller types would break the merged payment port and tests. The
  bridge lives in `PaymentBillerPortAdapter` instead (ADR 0002).
- **Extensibility:** adding FiberNet (hard case #8) changed only the adapter,
  configuration and one `BillerCode` value; ElectroCo v2 added a second adapter
  behind a property switch instead of editing the v1 adapter.

## Final code

- `src/main/java/com/paylink/paylink/biller/BillerAdapter.java` — common
  interface.
- `.../biller/ElectroCoAdapter.java`, `AquaCoAdapter.java`,
  `TopUpNetAdapter.java`, `ElectroCoV2Adapter.java`, `FiberNetAdapter.java` —
  one adapter per protocol.
- `.../biller/BillerAdapterRegistry.java` — factory/registry.
- `.../biller/BillerConfiguration.java`, `BillerProperties.java` — beans and
  configuration (timeouts, API version, HMAC secret from environment).
- `mock-billers/electroco-mock/`, `aquaco-mock/`, `topupnet-mock/` — mock
  servers used by Docker Compose.

## Tests

`ElectroCoAdapterTest`, `AquaCoAdapterTest`, `TopUpNetAdapterTest`,
`ElectroCoTimeoutTest`, `ElectroCoConfigurationTest`, `ElectroCoV2AdapterTest`,
`FiberNetAdapterTest`, and `ElectroCoV2SignatureTest` inside the ElectroCo mock
module. `docker compose up` runs the app against the mock servers with
`paylink.payment.biller=real`.

## Folders

See the single mapping table in [`docs/patterns/README.md`](README.md)
(rows: Adapter, Factory).
