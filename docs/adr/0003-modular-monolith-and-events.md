# ADR 0003: Modular Monolith with After-Commit Domain Events

- **Status:** Accepted
- **Date:** 2026-12-18
- **Owners:** Mahmoud (Biller Integration, DevOps) with the whole team
- **Related:** ADR 0001 (after-commit events), ADR 0002 (biller bridge), ADR 0004 (data ownership), `docs/patterns/ports-and-adapters.md`

## Context

PayLink is built by four team members in parallel during Phase 2. Each member
owns one or more modules, and the modules must be easy to test and change
without breaking the others. The code in `main` is one Spring Boot application
and one Maven project. It talks to one PostgreSQL database and runs locally with
Docker Compose. The repository already contains these module packages under
`src/main/java/com/paylink/paylink/`:

`account`, `wallet`, `payment`, `fees`, `fraud`, `biller`, `notification`,
`reconciliation`, `settings`, `audit`, plus the shared `events` package and the
REST layer `api`.

Two choices had to be made: how the system is split into deployable parts, and
how the parts talk to each other.

## Options considered

| Option | Short description | Pros | Cons |
|---|---|---|---|
| A. Layered monolith with shared services | One application, but all modules call each other's concrete services directly | Fastest to start, one deploy | Tight coupling: a change in one module touches others; hard to test a module alone; no clear owner boundary |
| B. Modular monolith + after-commit events **(chosen)** | One application; one package per module; communication through small ports and shared domain events | Simple deployment; modules tested in isolation; one transaction can protect money; notifications do not block payments; path to a broker later | One deployable and one scale unit; in-process events can be lost on crash; shared database |
| C. Microservices per module | Each module is its own service with its own API and database | Independent deploy and scale | Much more infrastructure and operations; distributed transactions for money are complex; network failures everywhere; no cloud/runner budget for Phase 2 |

## Decision

Use **Option B: a modular monolith with in-process, after-commit domain
events**.

### 1. One deployable, clear module packages

- One Maven project and one Spring Boot application (`PaylinkApplication`),
  started by `docker compose up` (the `app` service).
- Each module lives in its own package and owns its entities, repositories,
  services and exceptions. Other modules must go through a service interface or
  a port, not another module's repository.
- External systems sit behind ports. Payment declares `WalletPort`, `BillerPort`,
  `BillerCatalogPort`, `FeePort` and `FraudPort` in `payment/port/`. Real
  implementations are adapters (`WalletServiceAdapter`, `PaymentBillerPortAdapter`),
  and simulated implementations (`SimulatedAdaptersConfiguration`) keep the demo
  and the database-free tests self-contained.
- The biller transport is chosen explicitly with
  `paylink.payment.biller=simulated|real`. `real` uses
  `PaymentBillerPortAdapter` over Mahmoud's `BillerAdapterRegistry`; `simulated`
  is the default (see ADR 0002).

### 2. Events for notification, ports for synchronous needs

- Payment Processing publishes three shared records from
  `com.paylink.paylink.events`: `PaymentCompleted`, `PaymentFailed` and
  `PaymentUnknown`.
- Notifications listens with `@TransactionalEventListener(phase = AFTER_COMMIT)`
  in `PaymentNotificationListener`. The listener runs only after the payment
  transaction commits; a notification failure is caught and logged and cannot
  roll back the payment.
- `NotificationDispatcher` uses `Propagation.REQUIRES_NEW` for its own writes
  and keeps one `notification` row per payment, type and channel. Duplicate
  events are stopped by the unique key plus an existence check.
- Events are published only for conclusive outcomes (`PaymentCompleted`,
  `PaymentFailed`) and for the first move to `UNKNOWN` (`PaymentUnknown`).
  Rejected payments and idempotency replays publish nothing.
- **Current transport:** events use Spring's `ApplicationEventPublisher` inside
  the single JVM. The `rabbitmq` service and `SPRING_RABBITMQ_*` variables are
  present in `docker-compose.yml` as the prepared transport for a later phase,
  but the Phase 2 code does not yet publish to RabbitMQ. That is a deliberate
  scope decision, recorded in ADR 0001 and the observer pattern note.

### 3. One database, module-owned tables

- A single PostgreSQL 16 database with Flyway migrations (`V1`–`V15`, `V100`,
  `V101`). Each migration belongs to the module that owns the tables; the table
  map and access rules are in ADR 0004.
- Hibernate runs with `ddl-auto=validate`; Flyway is the only way the schema
  changes.

### 4. Health, deployment and checks

- The app exposes `/actuator/health` only; Docker Compose uses it for the `app`
  health check.
- CI (`.github/workflows/ci.yml`) runs Checkstyle, `mvn verify` with a real
  PostgreSQL 16 service and the 70% JaCoCo line gate, then `docker compose build`.
- `scripts/deploy.sh` and `scripts/rollback.sh` deploy and restore the stack on
  a team machine (see `docs/deployment-and-load-test.md`).

## Consequences

**Positive**

- The system has one build, one deploy and one database transaction boundary,
  which keeps payment, hold and ledger changes safe and simple.
- Modules were developed in parallel by different members; a module can be unit
  tested with fakes or with the simulated adapters without starting the others.
- Notification failures cannot change a payment result, and new observers can
  be added without changing Payment Processing.
- The seams are already in place: ports and events can later become HTTP calls
  or broker messages without changing the domain logic.

**Negative / accepted costs**

- The whole application scales as one unit. A heavy biller or report load uses
  resources shared with payments; a per-biller bulkhead reduces the worst case
  but does not replace separate scaling.
- In-process events are lost if the JVM crashes between commit and listener
  execution. For Phase 2 this is accepted because each notification is stored
  in the `notification` table and retried; moving events to RabbitMQ with an
  outbox is the planned fix.
- All modules share one database and one schema, so discipline is needed to
  respect table ownership (see ADR 0004).

## Follow-ups

1. Publish the same event records to RabbitMQ when more than one app instance
   or a background worker is needed.
2. Add a durable outbox if events must survive a crash between commit and
   publish.
3. If a module needs independent deployment or scaling later, extract it behind
   its existing port and replace the in-process adapter with an HTTP or broker
   adapter.
