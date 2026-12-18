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
k6 script load-test/payments.js, 20 payments per second for one minute against the mock billers: 1201 iterations, 0.00% HTTP failures, p(95) 107 ms. The brief asks for 100 per second. We reduced the rate because one card top-up is limited to 9000 EGP, so many funded wallets are needed. The script does not yet confirm that every payment reached COMPLETED.
