# Deployment, rollback and load test

## Pipeline
Every push and pull request runs .github/workflows/ci.yml: Checkstyle, mvn verify with a 70% JaCoCo gate, and docker compose build for all images.

## Deployment
scripts/deploy.sh runs docker compose up -d --build, waits for /actuator/health to return UP, and stores the deployed commit SHA. The stack runs locally with Docker Compose on a team laptop. We did not set up a self-hosted runner for automatic deployment on main, so deployment is triggered manually with this script.

## Rollback
scripts/rollback.sh checks out the previously deployed SHA and redeploys it. We verified it by deploying two commits and rolling back to the first one.

## Branch protection
A ruleset for main exists, but GitHub does not enforce rulesets on private repositories without a paid plan. We worked through pull requests and one review per change by agreement.

## Load test

The brief asks for 100 payments per second for one minute. On 2026-12-18 we ran the k6 script `load-test/payments.js` on the local stack (Spring Boot app on port 8080, PostgreSQL 16.6, and the three mock billers on ports 8081-8083) with the real biller adapters (`PAYLINK_PAYMENT_BILLER=real`). The mock ElectroCo adds its default 200 ms delay to each inquiry and payment call.

Run command and environment:

```powershell
$env:BASE_URL='http://localhost:8080'
$env:RATE='100'
$env:CUSTOMERS='700'
k6 run load-test/payments.js
```

The script creates and funds 700 customers during setup (one card top-up of 9000 EGP each) before the one-minute scenario starts. The run produced:

- 6000 iterations in the 60-second scenario (100 iterations/s, 0 dropped iterations).
- 0.00% HTTP failures (all requests returned 2xx).
- HTTP response time p(95) 369 ms, median 226 ms, average 221 ms, max 680 ms (threshold was p(95) < 3000 ms).
- 18000/18000 checks passed: inquiry 2xx, payment 2xx, and `payment completed` (`state == COMPLETED`). The database also showed exactly 6000 new payments, all in `COMPLETED`.
- No errors in the application log during the run.

Local test setup note: this run used a Hikari maximum pool size of 420 (prefilled before the run), PostgreSQL `max_connections=600`, and `synchronous_commit=off`. These are local load-test settings, not production defaults. With the default Hikari pool of 10 the 100/s run failed with connection timeouts: each payment also triggers six synchronous after-commit notification transactions (two per SMS, email and push channel), so the pool and local WAL writes had to be sized for the test.
