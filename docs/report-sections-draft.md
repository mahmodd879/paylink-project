# Report section drafts (quality analysis and deployment comparison)

This file holds draft text for the final report. It is not part of the app
runtime. The facts come from the repository: `docker-compose.yml`,
`scripts/deploy.sh`, `scripts/rollback.sh`, `.github/workflows/ci.yml`,
`pom.xml`, `application.properties` and `docs/deployment-and-load-test.md`.

## 1. Quality analysis

### 1.1 Modifiability

PayLink is a modular monolith: one Spring Boot application, one Maven build,
and one package per module (`account`, `wallet`, `payment`, `fees`, `fraud`,
`biller`, `notification`, `reconciliation`, `settings`, `audit`, `events`,
`api`). The modules are separated by ports and events instead of direct calls
to each other's repositories.

| Quality goal | How the code supports it | Evidence |
|---|---|---|
| Add or replace a biller | A new adapter implements `BillerAdapter`; `BillerAdapterRegistry` selects it by `BillerCode`. Payment code does not change. FiberNet (hard case #8) added one adapter, one enum value and configuration. | `biller/`, `docs/adr/0002-bridge-payment-and-biller-contracts.md`, `docs/patterns/adapter-factory.md` |
| Change fee rules without a rebuild | Fee strategies live behind `FeeStrategy` / `FeePort`; fee numbers are stored in `system_setting` (V100) and read through `ConfigService`. | `fees/`, `settings/`, `V100__create_system_setting.sql` |
| Change timeouts, retries and limits | Values are in `application.properties` and `system_setting`: inquiry validity 5m, idempotency retention 24h, retry delays 1m/5m/15m, biller connect/read timeouts 3s/10s, biller concurrency default 250. | `src/main/resources/application.properties`, `BillerProperties`, `docs/prompt-log.md` |
| Change the payment lifecycle safely | One transition table in `PaymentStateMachine`; every state change goes through it and an illegal move returns HTTP 409. | `payment/PaymentStateMachine.java`, `docs/patterns/state-payment-lifecycle.md` |
| Control database change | Flyway owns the schema (`V1`–`V15`, `V100`, `V101`); Hibernate runs with `ddl-auto=validate`. Each module owns its tables. | `src/main/resources/db/migration/`, `docs/adr/0004-data-ownership-per-module.md` |

Automated checks protect changes: CI runs Checkstyle, `mvn verify` against a
PostgreSQL 16 service, and a 70% JaCoCo line-coverage gate; the existing
coverage report is about 78.7% lines. The suite has 90 test files, including
`ConcurrentPaymentTest`, `PaymentBillerPortAdapterBulkheadTest` and the
reconciliation tests.

The main limit on modifiability is the single deployable: all modules share one
JVM, one build and one database. Module boundaries are enforced by package
rules, ports and code review, not by separate services.

### 1.2 Availability

The stack is a Docker Compose deployment on one machine. Availability is
supported by health checks, startup ordering, retries and isolation rather
than by multiple replicas.

| Mechanism | What it does | Where |
|---|---|---|
| Container health checks | `docker-compose.yml` checks PostgreSQL (`pg_isready`), RabbitMQ (`rabbitmq-diagnostics -q ping`), the three mock billers and the app (`/actuator/health`) every 5–10 seconds. | `docker-compose.yml` |
| Ordered startup | `app` starts only after `db`, `rabbitmq` and the three mock billers report healthy (`depends_on` with `condition: service_healthy`). | `docker-compose.yml` |
| Deployment health gate | `scripts/deploy.sh` polls `/actuator/health` up to 30 times with 5-second sleeps and exits non-zero if the app never returns `{"status":"UP"}`. | `scripts/deploy.sh` |
| Rollback | `scripts/rollback.sh` reads the previous deployed SHA from `.deploy-state.previous`, checks it out, rebuilds the stack and waits for health. The rollback path was verified by deploying two commits and returning to the first. | `scripts/rollback.sh`, `docs/deployment-and-load-test.md` |
| Timeout safety | A biller timeout becomes `UNKNOWN`, not a refused payment. The hold stays reserved; the retry job and callback decide the outcome. | `payment/`, `docs/patterns/state-payment-lifecycle.md` |
| Retry | Payment status is retried at 1m/5m/15m delays; notifications retry per channel up to the configured limit and mark a row `UNDELIVERED` instead of failing the payment. | `PaymentRetryServiceImpl`, `NotificationDispatcher`, `application.properties` |
| Bulkhead | Each biller has its own semaphore (default 250 concurrent calls). A slow biller rejects its own extra calls instead of blocking healthy billers. | `PaymentBillerPortAdapter`, `BillerProperties` |
| After-commit notifications | Listeners run after the payment commits; a notification failure cannot roll back a payment. | `PaymentNotificationListener` |

Known limits and gaps:

- One app instance and one database: if the host or the `app` container goes
  down, the service is unavailable until Docker restarts or someone redeploys.
  There is no load balancer or second replica.
- RabbitMQ is started and configured, but Phase 2 events use Spring's
  in-process `ApplicationEventPublisher`. An in-process event can be lost if
  the JVM crashes between commit and listener execution; the outbox/broker
  step is a planned follow-up (ADR 0003).
- A payment left `UNKNOWN` needs the retry job or the biller callback to reach
  a final state. Failed notifications are recorded as `UNDELIVERED`; there is
  no automatic operator alert.
- The deploy and rollback scripts rely on a local Git checkout and Docker
  Compose. They are a team-machine procedure, not a high-availability setup.

### 1.3 Performance

PayLink is designed so that the slowest step, the biller network call, does
not lock the whole system and does not cause double spending.

| Design choice | Effect on performance | Evidence |
|---|---|---|
| Per-biller bulkhead with non-blocking `tryAcquire` | Caps concurrent calls per biller and fails fast when a biller is saturated; request threads do not pile up waiting. | `PaymentBillerPortAdapter`, `BillerProperties.maxConcurrentCalls` (default 250) |
| Short database transactions around wallet holds and ledger writes | Locks are held only while money rows change, not during the remote biller call. | `WalletServiceImpl`, `PaymentServiceImpl` |
| Append-only ledger with indexes and unique constraints | Balances are computed from indexed rows; unique keys stop duplicate top-ups and holds at the database. | `V2`–`V7`, `WalletServiceImpl` |
| Idempotency check before side effects | A repeated request returns the stored payment with no second hold or biller call. | `payment/idempotent-payment.md` |
| Async mock-style notification channels after commit | Notification work runs after the payment response path and is independent per channel. | `PaymentNotificationListener`, `NotificationDispatcher` |
| Retry with fixed delays instead of tight polling | A slow bank or biller does not cause a busy loop; the retry scan runs every 30 seconds. | `paylink.payment.retry-scan-ms=30000`, `PaymentRetryServiceImpl` |
| Pagination on customer payment history | `V12` adds an index on `payment(customer_id, created_at)` for the customer history query. | `V12__index_payment_customer_created_at.sql` |

Measured performance so far:

- Existing local k6 run (`load-test/payments.js`, 20 payments per second for
  one minute against the mock billers): **1201 iterations, 0.00% HTTP
  failures, p(95) 107 ms** (`docs/deployment-and-load-test.md`).
- The brief asks for **100 payments per second for one minute**. That run has
  not been completed yet. The script supports `RATE=100`, but each virtual
  user needs a funded wallet; a card top-up is limited to 9000 EGP
  (`paylink.topup.max-amount`), so the setup must create enough funded
  customers before the run starts.
- The current script checks that the inquiry and payment responses are 2xx and
  that the payment response says `COMPLETED`; the last point should be
  confirmed in the report from the run output before the number is quoted as a
  final result.

This section reports only one measured load-test result. No production-like
latency or throughput numbers are claimed until the 100/s run is executed and
recorded.

## 2. Deployment comparison: local machine, VM and cloud

The repository currently ships only the local Docker Compose deployment:
`docker-compose.yml`, `scripts/deploy.sh` and `scripts/rollback.sh`. The
comparison below explains how that setup behaves and what would change on a VM
or in the cloud. It is a design comparison, not a claim that VM or cloud
deployments already exist.

| Aspect | Local machine (current setup) | Virtual machine (single VM) | Cloud (managed services) |
|---|---|---|---|
| What runs | `docker compose up`: app, PostgreSQL 16, RabbitMQ, and three mock billers on one laptop. | The same Compose stack, or app + database on one rented Linux VM with a public IP and firewall rules. | Container service or VMs for the app, managed PostgreSQL, managed message broker, image registry, load balancer, secrets manager. |
| Deploy procedure today | `scripts/deploy.sh`: copies `.deploy-state` to `.deploy-state.previous`, runs `docker compose up -d --build`, waits for `/actuator/health`. | Same script works if the VM has Git, Docker, Compose and access to the repo; deployment still needs someone to run it or a CI runner on the VM. | CI builds and pushes a versioned image; the platform rolls out a new revision; the pipeline promotes only after health checks pass. |
| Rollback | `scripts/rollback.sh` checks out the previous SHA from `.deploy-state.previous`, rebuilds and waits for health. Needs the old commit and image build to succeed. | Same SHA rollback works, but rebuilding on the VM takes time and needs the Git history and Docker build cache. | Re-point to the previous image digest or revision; much faster because images are already built and stored. |
| Build and dependencies | Requires Docker Desktop, Git, network to pull base images, and enough RAM/CPU for five containers plus Maven build. | Requires a provisioned VM with Docker, Git, firewall and disk space; one machine is both build host and runtime host. | Build happens in CI; runtime pulls signed images. No Maven, JDK or Git needed on the runtime host. |
| Database | PostgreSQL container on the laptop; data lives in the Docker volume and is lost if the environment is reset. | PostgreSQL can run on the VM, but backups, disk growth and upgrades are manual unless a managed database is used. | Managed PostgreSQL with automated backups, point-in-time recovery and scaling. |
| Secrets | Development defaults in Compose (`ELECTROCO_V2_SECRET` has a dev default; DB credentials are in the Compose file). | Secrets must move to VM environment files or a secret store, and the VM firewall must restrict ports. | Secrets manager / platform secret injection; no secrets in the repository. |
| Availability | Single machine; if the laptop sleeps or Docker stops, the service is down. | Single point of failure; a VM reboot stops the service; no automatic failover. | Multiple replicas across zones, health-check-based replacement and managed database failover. |
| Network and HTTPS | `http://localhost:8080`; mock billers on `8081`–`8083`; not reachable from the internet. | Public IP and firewall; HTTPS needs a reverse proxy (for example Nginx/Caddy) and a domain; mock billers should be replaced by real providers or restricted. | Load balancer or ingress with TLS, private networking between app and database, WAF/rate limiting options. |
| RabbitMQ / events | RabbitMQ container starts, but the app currently uses in-process Spring events. | Same code; RabbitMQ adds no benefit until events are published to it. | Managed broker plus an outbox becomes useful when there are multiple app instances or background workers. |
| Observability | `/actuator/health` and container logs on the laptop. | Need log rotation, metrics and alerting installed on the VM; no built-in dashboards. | Central logs, metrics, traces and alerts from the platform. |
| Cost and effort | Zero cloud cost; fastest for demos and grading; no setup beyond Docker. | Low monthly VM cost; moderate setup and maintenance (OS updates, TLS, backups, firewall). | Highest cost and setup, but least manual maintenance and best scaling/availability. |
| Fit for PayLink Phase 2 | Chosen: simple, repeatable demo and local load test with mock billers. | Reasonable next step if the app must be reachable by testers; still a single server. | The right target for production, but needs an image registry, managed DB, real biller credentials, external secrets and an automated pipeline before it is realistic. |

### 2.1 Why the local setup was chosen for Phase 2

- The course project has four team members and no cloud account, self-hosted
  runner or paid GitHub plan. `docker compose up` gives every member the same
  database schema, mock billers and app port with one command.
- `scripts/deploy.sh` and `scripts/rollback.sh` give a repeatable,
  health-checked deployment and rollback on a team machine without adding
  infrastructure the team cannot operate.
- A ruleset for `main` exists, but GitHub does not enforce it on a private
  repository without a paid plan, so deployment is manual and pull-request
  reviews are done by agreement (`docs/deployment-and-load-test.md`).

### 2.2 What moving to a VM or cloud would require

1. Build the app image in CI and push it to a registry; tag it with the commit
   SHA so rollback selects a known image instead of rebuilding from Git.
2. Replace Compose development defaults with real secrets and real biller base
   URLs; remove the mock billers from the production profile.
3. Add TLS termination and a domain, and restrict the database and RabbitMQ
   ports to the private network.
4. Add automated database backups and test a restore.
5. Move events to RabbitMQ (or add an outbox) before running more than one app
   replica, so notifications are not lost and are not sent twice.
6. Add metrics, alerts and centralized logs; keep `/actuator/health` as the
   readiness/liveness probe.

## 3. Open items before the final report

- Run the 100 payments/second k6 test for one minute with enough funded
  customers, verify payments reach `COMPLETED`, and update
  `docs/deployment-and-load-test.md` with the measured result. That requires
  Docker and k6; neither was available in the current environment when this
  draft was written.
- If the 100/s run cannot be completed, keep the report text explicit: the
  measured result is 20/s, the 100/s target is set in the script but not yet
  verified.
- The observer note still lives at `docs/observer-pattern-note.md`; the map in
  `docs/patterns/README.md` points to it.
