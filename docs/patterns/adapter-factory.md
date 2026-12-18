# Adapter and Factory: biller integration

## Problem
PayLink talks to billers that use different protocols: ElectroCo (REST and JSON), AquaCo (SOAP-style XML) and TopUpNet (asynchronous REST with a callback). Without a common boundary, the payment code would branch on the biller name everywhere, and adding a biller would touch the payment module.

## Before
Payment code would contain if/else branches on the biller name, with protocol details mixed into the business logic.

## Pattern applied
- Adapter: ElectroCoAdapter, AquaCoAdapter, TopUpNetAdapter, ElectroCoV2Adapter and FiberNetAdapter each implement BillerAdapter and hide one protocol behind inquire, pay and queryStatus.
- Factory (registry): BillerAdapterRegistry selects the adapter from the biller code, so no other module branches on biller names.

## AI refactoring prompt
Role: senior Java engineer. Context: Spring Boot, three billers with different protocols. Constraints: no if/else on biller names outside the integration module, BigDecimal for money, timeouts from configuration. Output: interface, adapters, registry.

## Critique of the AI answer
- It proposed a 5 second default read timeout inside the class. The brief requires 10 seconds from configuration, so the value moved to application.properties.
- It treated the TopUpNet "accepted" answer as success. The payment must stay pending until the callback arrives.
- I first suggested replacing our result types with the payment module types. The payment module already had a bridge built on the existing adapters, so that change was rejected and the pull request was closed.

## Final code
src/main/java/com/paylink/paylink/biller/. Adding FiberNet (hard case 8) changed only the adapter, the configuration and one enum value.

## Folders
| Pattern | Folder |
|---|---|
| Adapter | src/main/java/com/paylink/paylink/biller/ (the *Adapter classes) |
| Factory | src/main/java/com/paylink/paylink/biller/BillerAdapterRegistry.java |
