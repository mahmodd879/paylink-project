# CI Pipeline

The workflow lives in `.github/workflows/ci.yml` and runs on every push and
pull request to `main`.

## Stages

| Stage | Command | What it proves |
|---|---|---|
| Checkout | `actions/checkout@v4` | - |
| JDK 17 | `actions/setup-java@v4` (Temurin, Maven cache) | the project targets Java 17 |
| PostgreSQL 16 service | health check on `pg_isready` | integration tests run on the real database |
| Checkstyle | `mvn checkstyle:check` | no style violations |
| Build, test, coverage | `mvn verify` | all tests + JaCoCo line coverage >= 70% (BUNDLE) |
| Artifacts | `jacoco-report`, `surefire-reports` on failure | coverage and failure diagnosis |

The database connection is injected through
`SPRING_DATASOURCE_URL/USERNAME/PASSWORD`, so the same tests run against the
CI service, the local `docker compose` database, and a developer machine.

## Payment tests in the pipeline

- Unit tests (fakes, no Spring context): state machine, pay orchestration,
  idempotency, retry, commission, events, simulated biller, and the bridge to
  the biller adapters (`PaymentBillerPortAdapterTest`, 19 tests).
- The pipeline keeps `paylink.payment.biller=simulated` (the default in
  `src/test/resources/application.properties`), so `mvn verify` never needs the
  ElectroCo/AquaCo/TopUpNet mock servers. The real mode is exercised manually
  with `docker compose up -d` and `paylink.payment.biller=real`.
- Web tests: `PaymentControllerTest`, `BillInquiryControllerTest` through
  MockMvc.
- Integration tests on PostgreSQL: account/wallet/top-up/audit/notification.
- `ConcurrentPaymentTest` is a real transaction-boundary test on H2 with
  `spring.flyway.enabled=false` and `ddl-auto=create-drop`; Flyway SQL is
  PostgreSQL-specific, so the test creates its own schema and needs no
  database service.

## Running the same gate locally

```powershell
docker compose up -d db
$env:SPRING_DATASOURCE_URL      = "jdbc:postgresql://localhost:5432/paylink"
$env:SPRING_DATASOURCE_USERNAME = "paylink_user"
$env:SPRING_DATASOURCE_PASSWORD = "paylink_password"
mvn verify
```

Without a database:

```powershell
mvn -Dtest='!*IntegrationTest,!*RepositoryTest,!PaylinkApplicationTests' test
```

The second command skips the tests that need a live PostgreSQL; the pipeline
runs both.
