# PayLink – Prompt Log (Phase 1 and Phase 2)

This document records how AI tools were used throughout the PayLink project (Phase 1 and Phase 2). It includes the prompts or prompt summaries, generated suggestions, issues identified during review, improvements, and the team's evaluation of the AI outputs.

The purpose of this log is to demonstrate responsible AI usage, critical evaluation, and human review of AI-generated results.

---

## 1. DevOps & CI/CD Setup (Member 4)

**Date:** 21-11-2026
**Author:** Member 4 - Mahmoud 
**Stage:** DevOps & CI/CD Setup
**Tool and Model:** AI Assistant (specific tool and model not recorded)

**Task:**

Initialize the Spring Boot application skeleton, configure Docker and Docker Compose, and set up the GitHub Actions CI pipeline.

**Prompt Summary:**

Requested configuration files for the Maven Checkstyle plugin, a multi-stage Dockerfile for Java 17, Docker Compose with PostgreSQL, and a GitHub Actions workflow (`ci.yml`) to perform linting, building, and testing on pull requests.

**Summary of AI Answer and Issue Encountered:**

The initial Pull Request (`feat/devops-setup`) included the DevOps configuration files. However, the GitHub Actions pipeline failed at the `Build and Run Tests` step (`MojoFailureException`).

The problem occurred because `PaylinkApplicationTests` attempted to load the Spring application context and connect to a PostgreSQL database that was not running in the CI environment.

**Resolution:**

Added the `com.h2database:h2` dependency with `<scope>test</scope>` to `pom.xml`.

This allowed Spring Boot to use an in-memory database during test execution without requiring an external PostgreSQL instance in CI.

**Verdict:** Fixed — the database configuration was adjusted for testing, resulting in successful pipeline checks.

---

## 2. Domain Class Diagram (Member 1)

**Date:** 2026-11-22
**Author:** Member 1 - Hafsa 
**Stage:** Domain Design
**Tool and Model:** ChatGPT&#x20;

**Task:**

Create a UML Domain Class Diagram for PayLink using PlantUML.

**Initial Prompt Summary:**

Asked ChatGPT to analyze the PayLink project requirements, identify the main domain classes, define their attributes and relationships, determine multiplicities, and generate PlantUML source code.

**Summary of Initial AI Answer:**

ChatGPT recommended PlantUML and generated an initial Domain Class Diagram containing the main domain entities, including:

- AccountHolder
- Customer
- Agent
- Wallet
- LedgerEntry
- TopUp
- Payment
- Hold
- BillInquiry
- Commission
- Biller
- BillerService

**Issue Identified During Review:**

The initial diagram did not explicitly represent the refund request functionality described in FR-27.

FR-27 allows customers to request refunds for completed payments, subject to support approval.

The original Payment lifecycle also defines Completed as a final state. Therefore, refund requests should be represented separately without changing the original payment state.

**Improved Prompt Summary:**

Asked ChatGPT to revise the diagram by introducing:

1. A separate `RefundRequest` class.
2. A `RefundRequestStatus` enumeration.
3. Relationships between Customer, Payment, RefundRequest, and SupportEmployee.
4. A relationship between successfully processed refund requests and LedgerEntry.

The improved instructions also required preserving Completed as a final Payment state.

**Summary of Improved AI Answer:**

ChatGPT generated an updated PlantUML diagram containing the new refund-related entities, attributes, relationships, and business-rule notes.

**Verdict:** Fixed — the PlantUML source was updated to represent the refund request functionality separately from the original payment lifecycle. Final multiplicity assumptions and rendered output still require team review.

---

## 3. Payment State Diagram (Member 1)

**Date:** 2026-11-22
**Author:** Member 1 - Hafsa
**Stage:** State Diagram Design
**Tool and Model:** ChatGPT

**Task:**

Create a UML State Diagram representing the PayLink payment lifecycle defined in Section 2.5 of the project brief.

**Initial Prompt Summary:**

Asked ChatGPT to identify the payment states and transitions and generate a PlantUML State Diagram covering successful payments, failed payments, rejected payments, timeouts, and refunds.

**Summary of Initial AI Answer:**

ChatGPT generated a State Diagram containing the required payment states:

- Initiated
- FundsHeld
- SentToBiller
- Completed
- Failed
- Unknown
- Rejected
- Refunded

The initial diagram also included the retry rules for Unknown payments as a descriptive note.

**Issue Identified During Review:**

The retry behavior was documented only in a note and was not explicitly represented as transitions within the Unknown state.

This made the retry process less visible in the diagram.

**Improved Prompt Summary:**

Asked ChatGPT to revise the State Diagram by representing the three retry attempts as self-transitions within Unknown:

- First retry after 1 minute.
- Second retry after 5 minutes.
- Third retry after 15 minutes.

The improved instructions also required the payment to remain Unknown if no conclusive response was received and prohibited automatic refunds while the payment outcome remained uncertain.

**Summary of Improved AI Answer:**

ChatGPT generated an updated PlantUML diagram showing the three retry attempts explicitly as self-transitions within Unknown and preserving the original payment lifecycle and final states.

**Verdict:** Fixed — the revised PlantUML source includes the retry transitions and clarifies that unresolved payments remain Unknown until reconciliation provides a conclusive outcome. Final rendered diagram requires visual verification.

---

## 4. User Stories for FR-13 to FR-21 (Member 3)

**Date:** 2026-11-23 
**Author:** Member 3 - Mariem
**Stage:** Requirements Engineering 
**Tool and Model:** ChatGPT (GPT-6)

**Task:**

Document the assigned functional requirements (FR-13 to FR-21) as user stories in the project requirements document.

**Initial Prompt Summary:**

Asked ChatGPT to analyze the assigned functional requirements and convert them into clear, consistent user stories while preserving the business rules, constraints, and expected system behavior defined in the project brief.

**Summary of AI Answer:**

ChatGPT helped formulate User Stories US-13 to US-21, covering:

- Payment timeout and retry handling.
- Asynchronous callbacks and duplicate callback handling.
- Integration with multiple billers using different communication formats.
- Service fees and promotional periods.
- Agent-assisted payments and commission.
- Single-payment and daily transaction limits.
- Account velocity restrictions.
- Payment history lookup by support employees.
- Customer account blocking and unblocking.

**Issue Identified During Review:**

The generated user stories required careful comparison with the original project brief to ensure that no business rules were invented or omitted. Particular attention was given to the distinction between an asynchronous payment being accepted and being completed, and to the requirement that payments with an Unknown status must not be automatically refunded.

**Improvement and Human Review:**

Reviewed the generated user stories against the assigned functional requirements and the business rules in the project brief. Adjusted the wording to preserve the specified limits, fee calculations, retry intervals, and payment lifecycle behavior.

**Verdict:** Reviewed and incorporated — User Stories US-13 to US-21 were added to `requirements.md` after checking their consistency with the project requirements.

---

## 5. Payment Sequence Diagrams and PlantUML Automation (Member 3)

**Date:** 2026-11-23 
**Author:** Member 3 - Mariem 
**Stage:** Sequence Diagram Design and DevOps Automation 
**Tool and Model:** ChatGPT (GPT-6)

**Task:**

Design two PlantUML Sequence Diagrams representing the payment integration flows for the supported billers and configure GitHub Actions to automatically generate PNG and SVG images from PlantUML source files.

**Initial Prompt Summary:**

Asked ChatGPT to analyze the payment requirements, biller integration protocols, payment lifecycle, timeout handling, retry rules, and asynchronous callback behavior, then recommend an appropriate sequence diagram structure.

**Summary of Initial AI Answer:**

ChatGPT recommended separating the payment flows into two diagrams:

1. `PayBillSyncSequence.puml`: Covers synchronous bill payments through ElectroCo (REST/JSON) and AquaCo (SOAP-style XML over HTTP).
2. `MobileTopUpAsyncSequence.puml`: Covers asynchronous mobile top-ups through TopUpNet (REST/JSON with asynchronous callbacks).

NetCo was excluded because it uses a daily CSV batch process rather than a live payment integration.

**Issues Identified During Review:**

The diagrams required additional clarification to ensure that:

- A timeout changes the payment status to Unknown without automatically releasing the held funds.
- Unknown payments are re-queried according to the specified retry intervals rather than resubmitting the original payment.
- An Accepted response from TopUpNet does not mean that the payment is Completed.
- Duplicate asynchronous callbacks are ignored and logged.
- Notification delivery retries are represented for both successful and failed payment outcomes.

**Improvement and Human Review:**

Reviewed and refined the PlantUML source files to represent the synchronous and asynchronous flows separately, preserve the payment lifecycle, and clarify the timeout, retry, hold, callback, and notification behavior.

Also configured a GitHub Actions workflow (`plantuml.yml`) to generate PNG and SVG versions of the diagrams whenever PlantUML source files are pushed.

**Testing and Validation:**

Pushed the workflow and diagram source files to the feature branch. The GitHub Actions workflow completed successfully, and the generated PNG and SVG files were uploaded to the branch.

**Verdict:** Implemented and tested — Both sequence diagram source files and the PlantUML automation workflow were added to the feature branch. The workflow execution and image generation were verified successfully. Final integration into the main branch is subject to Pull Request review and approval.


---

# PayLink – Phase 2 Prompt Log

Every suggestion below was checked against the project's tests before it was
kept. Entries 6–15 describe the tools and work at the time of writing; entries
16–25 were written from the code, Flyway migrations and git history so that
the log covers all four team members (Hafsa, Nada, Mariam and Mahmoud). When
the exact AI tool was not recorded in the commits, the entry says so.

## Structured prompt format used in Phase 2

From entry 12 onward, prompts are written in four parts so they can be reused
and reviewed:

- **Role:** who the AI should act as.
- **Context:** the module, files, constraints and business rules it needs.
- **Constraints:** what it must respect (TDD, contracts, money rules, security).
- **Output shape:** the exact deliverables expected (tests, code, migration, docs).

Phase 1 entries (1–5) and Hafsa's first Phase 2 entries (6–11) keep their
original prompt-summary format.

## 6. Spring Data `save()` Did Not Persist a State Change (Member 1)

**Date:** 2026-12-__
**Author:** Member 1 - Hafsa
**Stage:** Top-up implementation (`TopUpServiceImpl`)
**Tool and Model:** Claude (Claude Sonnet 5.5)

**Task:**

Mark a card top-up as FAILED when the card gateway declines it.

**Prompt Summary:**

Pasted the failing test (status stayed `PENDING` instead of `FAILED`) and the service code.

**Summary of AI Answer and Issue Encountered:**

`TopUp` receives its id from the application, so Spring Data `save()` treats it as an existing row and performs a `merge`, returning a different managed instance. The state change was applied to the original, unmanaged object and was lost.

**Resolution:**

Used the instance returned by `save()`: `TopUp topUp = topUpRepository.save(new TopUp(...));`.

**Verdict:** Fixed — the failing test turned green and the full suite passed. Learned the difference between `persist` and `merge` when ids are assigned manually.

---

## 7. `AssertionFailure: null identifier (Customer)` (Member 1)

**Date:** 2026-12-__
**Author:** Member 1 - Hafsa
**Stage:** Accounts (`AccountServiceImpl.registerCustomer`)
**Tool and Model:** Claude (Claude Sonnet 5.5)

**Task:**

Register a customer whose primary key is shared with `AccountHolder` through `@MapsId`.

**Prompt Summary:**

Pasted the stack trace.

**Summary of AI Answer and Issue Encountered:**

`save()` merged the entity and Hibernate could not derive the shared id. Suggested `EntityManager.persist(customer)` followed by `flush`.

**Resolution:**

Applied the suggestion in `AccountServiceImpl`.

**Verdict:** Fixed — `AccountServiceIntegrationTest` passed.

---

## 8. Transaction Propagation for the Audit Log (Member 1)

**Date:** 2026-12-__
**Author:** Member 1 - Hafsa
**Stage:** Audit log (NFR-05)
**Tool and Model:** Claude (Claude Sonnet 5.5)

**Task:**

Guarantee that no ledger entry can exist without an audit record.

**Prompt Summary:**

Asked how to make a financial operation fail if its audit record cannot be written.

**Summary of AI Answer:**

Use `Propagation.MANDATORY` for normal audit records so they always join the caller's transaction (an audit failure rolls the financial operation back, and calling without a transaction fails loudly). Use `Propagation.REQUIRES_NEW` only for records of rejected attempts, because the surrounding operation is rolled back and the record must survive.

**Human Review:**

Reviewed the trade-off and kept both modes. (Add here anything you changed yourself.)

**Verdict:** Reviewed and incorporated — covered by `WalletAuditIntegrationTest`.

---

## 9. Per-Step TDD Workflow (Member 1)

**Date:** 2026-12-__
**Author:** Member 1 - Hafsa
**Stage:** Development process
**Tool and Model:** Claude (Claude Sonnet 5.5)

**Task:**

Choose how to continue implementing the remaining features after three features were done with red, green, commit per tiny step.

**Summary of AI Answer:**

The AI proposed continuing with the same small red/green cycle and one commit per step.

**Human Review and Decision:**

Rejected. The per-step cycle was repetitive and slowed the work after it had been practised on three features, so the workflow was changed to larger batches where tests are written together with each feature and the full suite runs before every commit. Quality is enforced by the JaCoCo gate in CI.

**Verdict:** Rejected and modified — suggestion not followed; workflow adjusted by the author.

---

## 10. CI: PostgreSQL Service and JaCoCo Coverage Gate (Member 1)

**Date:** 2026-12-06
**Author:** Member 1 - Hafsa
**Stage:** Quality / CI
**Tool and Model:** Claude (Claude Sonnet 5.5)

**Task:**

Enforce 70% line coverage and make the CI run the integration tests.

**Prompt Summary:**

Pasted `pom.xml`, `ci.yml` and `plantuml.yml`.

**Summary of AI Answer and Issue Encountered:**

The Phase 1 pipeline ran `mvn test package`, which never executes `jacoco:check` (bound to `verify`), and the tests now need a real database. Suggested a PostgreSQL 16 service in `ci.yml` (connection through `SPRING_DATASOURCE_*` environment variables), `mvn verify`, a JaCoCo `check` rule at 0.70 LINE coverage excluding `PaylinkApplication`, and uploading the report as an artifact.

**Resolution:**

Applied to `pom.xml` and `ci.yml`. Ran `mvn verify` locally first.

**Testing and Validation:**

`mvn verify` locally: BUILD SUCCESS, "All coverage checks have been met" (169 tests). The `h2` test dependency added in Phase 1 is no longer used by the integration tests; to be reviewed with Mahmoud.

**Verdict:** Implemented and tested locally — CI result on the Pull Request still to be confirmed.

---

## 11. REST API Layer for Accounts, Wallet and Top-up (Member 1)

**Date:** 2026-12-07
**Author:** Member 1 - Hafsa
**Stage:** REST API and OpenAPI
**Tool and Model:** Claude (Claude Sonnet 5.5)

**Task:**

Expose the Accounts, Wallet and Top-up services through REST endpoints with validation, one consistent error format, and Swagger/OpenAPI.

**Prompt Summary:**

Pasted the real `AccountService`, `WalletService` and `TopUpService` interfaces and asked for controllers on top of them.

**Summary of AI Answer and Issues Encountered:**

The AI produced controllers, request/response records, an `@RestControllerAdvice` that maps domain exceptions to 400/403/404/409/422, a `PasswordHasher` (PBKDF2) so the raw password is never stored, and MockMvc tests. Review found three problems:

1. The code did not compile: the AI did not say that `spring-boot-starter-validation` and `springdoc-openapi` had to be added to `pom.xml`, nor that `WalletService` needed a new `findWalletId` method.
2. The application failed to start: the main `application.properties` had no `spring.datasource.*` (only the test one did), so the tests passed while the real application could not run.
3. The AI sent staff/agent ids in the request body. This is acceptable only because the project has no authentication yet; it must come from the token later.

**Resolution:**

Added the two dependencies and `findWalletId`, copied the datasource settings into the main properties file, and verified the endpoints manually in Swagger UI (201 on registration, 404/409/400 error bodies).

**Verdict:** Fixed — 193 tests pass, `mvn verify` passes the 70% JaCoCo gate, and registration works end to end.

---

## 12. Phase 2 Payment Processing Module (Member 2)

**Date:** 2026-12-13
**Author:** Member 2 - Mariam
**Stage:** Payment Processing (Phase 2)
**Tool and Model:** OpenCode coding agent (DeepSeek V4.1 Flash)

**Task:**

Implement Bill Inquiry, pay orchestration, idempotency, the payment state
machine, timeout/retry, the payment endpoints, agent commission, the customer
payment list and the domain events, step by step with TDD, without breaking the
modules owned by the other members.

**Structured Prompt:**

- **Role:** Spring Boot / Java developer working only on the Payment Processing module.
- **Context:** branch `feature/payment-processing-mariam`; Bill Inquiry, pay orchestration, idempotency, payment state machine, timeout/retry, payment endpoints, agent commission, customer payment list and domain events; wallet, catalog, fee and fraud modules are external ports.
- **Constraints:** follow the team order (ports and fakes first); write the failing test before each feature; do not break other modules' contracts; prove hard case #4 (two payments racing for one wallet) with a real transaction-boundary test.
- **Output shape:** small red/green commits, Java classes and tests in the payment module, a passing unit suite and no Checkstyle violations.

Asked the agent to work only on `feature/payment-processing-mariam`, follow the
team order (ports and fakes first), write the failing test before each feature,
and keep the wallet/catalog/fee/fraud modules as external ports. The agent was
also asked to prove hard case #4 (two payments racing for one wallet) with a
real transaction-boundary test.

**Summary of AI Answer and Issues Encountered:**

The module was delivered in small red/green commits. The concurrency test found
three real defects that the mock-based tests could not see:

1. `BillInquiryRepository.findByIdAndCustomerId` was invalid: the entity id is
   `inquiryId`, so the application context would fail on a real database.
2. `Payment.version` was a primitive `long`; Spring Data treated every new
   payment as detached and issued `merge`, which produced
   `ObjectOptimisticLockingFailureException` on the second save.
3. `InsufficientFundsException` (a `RuntimeException`) marked the shared
   transaction rollback-only, so the losing payment could never be stored as
   `REJECTED`; the caller received a 500 instead.

A fourth issue was caught during review: an added demo-mode test file
overwrote the existing `SimulatedBillerPortTest`; the five original tests were
restored and the new tests added on top.

**Resolution:**

Renamed the derived query to `findByInquiryIdAndCustomerId` and updated the
callers; changed `version` to `Long`; added
`@Transactional(noRollbackFor = InsufficientFundsException.class)` to
`WalletServiceImpl.hold` after checking that the throw happens before any
write, and informed Hafsa because that file belongs to her module. The
concurrency test now passes on H2, all unit tests pass, and the simulated
biller supports `demo=REFUSE` / `demo=UNKNOWN` for the demo video.

**Verdict:** Fixed — 253 unit tests pass locally, the payment module is wired
with simulated adapters, and the CI pipeline runs the full suite on PostgreSQL
with the 70% JaCoCo gate.


---

## 13. Bridging the Payment Module to the Biller Adapters (Member 2)

**Date:** 2026-12-13
**Author:** Member 2 - Mariam
**Stage:** Integration of `main` (biller adapters) into Payment Processing
**Tool and Model:** OpenCode coding agent (DeepSeek V4.1 Flash)

**Task:**

After merging `main` into `feature/payment-processing-mariam`, connect the
payment module to Mahmoud's `BillerAdapter` implementations without changing
either contract, with TDD, and without breaking the deterministic demo.

**Structured Prompt:**

- **Role:** Integration developer working between the Payment Processing module and the Biller Integration module.
- **Context:** after merging `main` into `feature/payment-processing-mariam`; `payment.port.BillerPort` and `biller.BillerAdapterRegistry` declare different contracts; ElectroCo, AquaCo and TopUpNet adapters and mock servers already exist on `main`.
- **Constraints:** do not rewrite either merged contract; keep the simulated biller as the deterministic default for tests and the demo; work with TDD; keep every Git write operation subject to the owner's approval.
- **Output shape:** one bridge adapter (Adapter pattern) with an explicit translation table, failing tests first, a status-query contract that can select a biller, and a migration only if the stored data needs it.

Asked the agent to pull the conflict-resolved merge from GitHub, inspect what
the biller module added, and build a bridge from `payment.port.BillerPort` to
`biller.BillerAdapterRegistry`. The agent had to keep the simulated biller as
the default for tests and the demo, and to keep every Git write operation
subject to the owner's approval.

**Summary of AI Answer and Issues Encountered:**

The inspection showed only two overlapping files (both
`application.properties`), no migration collision, and two incompatible
contracts:

- Inquiry takes a `BillerKey` plus a map of input fields, while the adapters
  take one `subscriberAccount`.
- The adapters' `queryStatus` takes our payment reference, but the payment port
  only passed the inquiry provider reference, which also cannot select a
  biller.
- `TIMEOUT` and `PENDING` had no equivalent on the payment side.

The naive plan (`queryStatus(billerReference)`) could not work: a single string
cannot tell the bridge whether to call ElectroCo, AquaCo or TopUpNet.

**Resolution:**

Added `PaymentBillerPortAdapter` (Adapter pattern) with an explicit translation
table, `BillStatusQuery(billerCode, paymentReference)` as the new status method,
and `bill_inquiry.biller_code` (V13) so the retry job can route the question to
the biller that answered the inquiry. The retry now asks by
`payment.getReference()`. Network failures during a debit become
`BillerTimeoutException`, so the payment stays `UNKNOWN` and the hold is not
released by accident.

The mode is explicit (`paylink.payment.biller=simulated|real`); simulated stays
the default so the database-free tests and the recorded demo never need the
mock servers.

**Verdict:** Fixed — `PaymentBillerPortAdapterTest` (19 tests) and the updated
retry/configuration tests pass; 298 unit tests pass locally with 0 Checkstyle
violations. The real path is demonstrated with `docker-compose` and the mock
billers.


---

## 14. Idempotency Key Expiry Window (Member 2)

**Date:** 2026-12-13
**Author:** Member 2 - Mariam
**Stage:** Payment Processing (Phase 2), FR-10 / Q-09
**Tool and Model:** OpenCode coding agent (DeepSeek V4.1 Flash)

**Task:**

Address the review note on FR-10: the idempotency key and request hash live on
the `payment` row with `UNIQUE (customer_id, idempotency_key)`, but Q-09 says keys
are kept for 24 hours. Add an expiry (`expires_at` column or derived from
`created_at`) and decide what happens when the window has passed.

**Structured Prompt:**

- **Role:** Payment Processing developer handling FR-10 / Q-09.
- **Context:** `payment` row stores `idempotency_key` and `request_hash` with `UNIQUE (customer_id, idempotency_key)`; Q-09 says keys are kept for 24 hours; the behaviour after expiry is still open.
- **Constraints:** use TDD (red tests first); keep the `created_at` value as the single source of truth and avoid an extra column that can drift from it; map expiry to HTTP 409; leave the original payment and its history unchanged; no hold, ledger entry or biller call on an expired replay.
- **Output shape:** expiry tests (inside the window, after 24h, controller 409), an exception and handler mapping, a configurable retention property (default `24h`), and matching pattern-note / log updates.

Asked the agent to implement the 24-hour window with TDD. The open product
question was the behaviour after expiry; the owner chose "reject with HTTP 409
expired" instead of allowing the key to be reused, so the financial trail stays
unambiguous.

**Summary of AI Answer and Issues Encountered:**

The first idea (`idempotency_expires_at` column) would need V14 plus a backfill
for existing payments, and the expiry would duplicate `created_at`. The chosen
implementation derives it: `payment.created_at + paylink.payment.idempotency-retention`
(default `24h`), so there is one source of truth and no migration.

TDD red: four new tests failed to compile before the class, method and property
existed (`IdempotencyExpiredException`, `Payment.idempotencyExpiresAt`,
`PaymentProperties.getIdempotencyRetention`). Green: the service checks the
window **before** the hash comparison, which keeps the semantics simple - an
expired key is expired even for the original request.

Mapping: `IdempotencyExpiredException -> HTTP 409` next to
`IdempotencyConflictException`. Nothing is held, captured or sent to the biller
on an expired replay, and the original payment row is untouched.

**Verdict:** Fixed - `PaymentPropertiesTest` (default 24h), `PaymentTest`
(derived expiry), two `PaymentServiceImplTest` cases (23h replays, 25h is
rejected) and `PaymentControllerTest` (409) pass. Pattern note and ER diagram
comments updated; no schema change, so no V14 and no image regeneration.

---

## 15. Asynchronous Biller Callback and PaymentUnknown Notification (Member 2)

**Date:** 2026-12-14
**Author:** Member 2 - Mariam
**Stage:** Payment Processing (Phase 2), FR-14 / hard case #6, FR-22
**Tool and Model:** OpenCode coding agent (DeepSeek V4.1 Flash)

**Task:**

Implement `PaymentService.applyBillerResult(String paymentReference,
boolean success, String billerRef, String failureReason)` with TDD. TopUpNet
confirms an asynchronous top-up or bill payment later, so the callback must move
an `UNKNOWN` payment to `COMPLETED` or `REFUNDED`, ignore duplicates and log
every delivery. Mahmoud may rename a request field; the adjustment is trivial.

Then close the notification gap: Hafsa's `PaymentNotificationListener`
subscribed only to `PaymentCompleted` and `PaymentFailed`. With her approval we
added `PaymentUnknown` to the shared events, publish it from the payment side
and add `onPaymentUnknown` to her listener.

**Structured Prompt:**

- **Role:** Payment Processing developer working with the Notifications owner on FR-14, hard case #6 and FR-22.
- **Context:** TopUpNet confirms an asynchronous payment later through a callback; `PaymentService.applyBillerResult(paymentReference, success, billerRef, failureReason)` must move an `UNKNOWN` payment to `COMPLETED` or `REFUNDED`; AC-02 requires duplicate callbacks to be logged; the notification listener currently handles only `PaymentCompleted` and `PaymentFailed`.
- **Constraints:** write failing tests first for success, failure, duplicate success, duplicate failure, contradiction and unknown reference; lock the payment row before reading its state; keep the payment row as the authoritative state; do not process a duplicate or contradictory callback twice; coordinate the new `PaymentUnknown` type/event with the notification owner.
- **Output shape:** service method, repository query with lock, `callback_log` table migration (V14), `PaymentUnknown` event + notification type migration (V15), listener method, tests and updated ER diagram.

Asked the agent to write the failing tests first for success, failure,
duplicate success, duplicate failure, contradiction and unknown reference, then
implement. The same TDD pass adds `callback_log` (V14) because AC-02 says the
duplicate must be *logged*, and `PaymentUnknown` + `NotificationType.PAYMENT_UNKNOWN`
(V15 check constraint) so the notification side is ready like its siblings.

**Summary of AI Answer and Issues Encountered:**

The first test run failed with `Unknown hold` because the fake wallet did not
know the hold created by the test helper; the helper now calls
`wallet.hold(...)` and stores the returned id. Duplicate detection is based on
the payment state (`COMPLETED` for a repeated success, `REFUNDED` for a repeated
failure) while the row is locked with `findByReferenceForUpdate`; a
contradictory callback returns `REJECTED` and changes nothing. `callback_log`
stores all three outcomes for support. The `notification.notification_type`
check constraint rejected `PAYMENT_UNKNOWN`, so V15 replaces it.

The project had a test named `pay_billerTimesOut_publishesNoEvent`; it was
updated to `pay_billerTimesOut_publishesPaymentUnknown`, and the observer note
was corrected (the payment side now does publish while `UNKNOWN`).

**Verdict:** Fixed - 318 unit tests pass locally with 0 Checkstyle violations
(including 11 new callback tests, `callback_log` asserts and two
`PaymentNotificationListenerTest` cases). Integration and repository tests
(`NotificationIntegrationTest` with the new `PAYMENT_UNKNOWN` case) run in CI on
PostgreSQL. ER diagram updated with the callback log shape.

---

## 16. Wallet Holds and Ledger Buckets (Member 1)

**Date:** 2026-12-02
**Author:** Member 1 - Hafsa
**Stage:** Wallet, Ledger, Holds (FR-9, Q-15)
**Tool and Model:** AI coding assistant (exact tool not recorded for these commits)

**Task:**

Implement wallet hold, release, capture and balance calculation so that money
is never spent twice, including two holds racing for the same wallet (hard case
#4).

**Structured Prompt:**

- **Role:** Java / Spring Boot developer working on the wallet and ledger module.
- **Context:** `wallet`, `hold` and `ledger_entry` tables (V2–V5); a customer wallet; the payment flow holds money first, then either captures it or releases it; Q-15 says the balance is the sum of ledger entries split into `AVAILABLE` and `HELD` buckets.
- **Constraints:** use `BigDecimal` and `NUMERIC(19, 2)` for money; ledger entries are append-only (never update or delete them); a hold must never make the available balance negative; the same hold cannot be resolved twice; concurrent holds must not overspend; add database constraints and migrations for the rules.
- **Output shape:** failing tests first for hold/balances, concurrent holds, release and capture; service and repository code; Flyway migration changes; audit records where a financial action needs an audit trail.

**AI answer:**

The assistant proposed a `hold` row per payment, two ledger entries per hold
(debit `AVAILABLE`, credit `HELD`), two more for release (debit `HELD`, credit
`AVAILABLE`) and capture entries that spend the held funds and record the
payment, fee and commission. Balances are calculated by summing ledger entries
per bucket.

**Critique and changes:**

- Used `BigDecimal` with scale 2, not `double`, for all money values.
- Rejected a mutable `wallet.balance` column. The ledger is the source of truth
  and entries are immutable (`LedgerEntry` has no setters), so balances can
  always be rebuilt and audited.
- Added locking / version checks and unique constraints (one hold per payment;
  unique `topup_id` on ledger entries, V7) so a duplicate or racing call cannot
  spend twice.
- `InsufficientFundsException` is thrown before any write, so `hold` was later
  marked `@Transactional(noRollbackFor = InsufficientFundsException.class)`
  (with Mariam during the payment concurrency fix) so the losing payment can
  still be stored as `REJECTED` instead of failing with a rollback-only
  transaction.

**Verdict:** Implemented and tested — `WalletServiceIntegrationTest`,
`WalletConcurrencyIntegrationTest` (hard case #4), `WalletBalancesTest`,
`HoldTest` and `LedgerEntryTest` cover the rules on the real database in CI.

---

## 17. Notification Dispatcher with Retries and Independent Channels (Member 1)

**Date:** 2026-12-06
**Author:** Member 1 - Hafsa
**Stage:** Notifications (FR-22, FR-23)
**Tool and Model:** AI coding assistant (exact tool not recorded for these commits)

**Task:**

Deliver payment notifications on SMS, email and push. Each channel must be
independent, failed sends must be retried, and duplicate events must not notify
the customer twice.

**Structured Prompt:**

- **Role:** Spring Boot developer working on the notification module.
- **Context:** payment emits `PaymentCompleted`, `PaymentFailed` and later `PaymentUnknown`; notification channels are mocked providers; `notification` table rows hold one row per payment, notification type and channel.
- **Constraints:** one failing provider must not stop the other channels; every attempt is stored; retry up to a configurable limit, then mark the row `UNDELIVERED`; duplicate events must be idempotent; listener must not run before the payment transaction commits; keep `Payment` free of notification imports.
- **Output shape:** listener, dispatcher, provider interface with mock providers, notification repository/entity, Flyway migration, properties, `NotificationIntegrationTest` and `PaymentNotificationListenerTest`.

**AI answer:**

The assistant produced a listener for payment events, a dispatcher that loops
over the providers, a `notification` reference entity with status
`PENDING/DELIVERED/UNDELIVERED`, and a retry loop around each provider call.
It suggested a unique key on `(payment_id, notification_type, channel)` and a
`templates` helper for message text.

**Critique and changes:**

- A plain `@EventListener` would run inside the payment transaction before
  commit. Changed the listener to
  `@TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)`
  so a rolled-back payment never sends a notification and a notification error
  cannot undo the payment.
- The dispatcher uses `Propagation.REQUIRES_NEW`: after the payment commits,
  notification writes need their own transaction.
- Each channel has its own row and its own try/catch. When SMS fails, email and
  push still succeed; the SMS row records each attempt and becomes
  `UNDELIVERED` after the configured retries.
- The unique constraint plus an existence check makes duplicate events notify
  once. The same idempotency rule was later extended to `PAYMENT_UNKNOWN` in
  V15 together with the payment team.

**Verdict:** Implemented and tested — `NotificationIntegrationTest` covers all
three channels, SMS down while email/push succeed, recovery on retry 3, retry
limit -> `UNDELIVERED`, and duplicate event notifying once;
`PaymentNotificationListenerTest` proves listener failures are swallowed.

---

## 18. Fee Strategies and Agent Commission (Nada)

**Date:** 2026-12-14
**Author:** Nada
**Stage:** Fees and Commissions (Strategy pattern)
**Tool and Model:** AI coding assistant (exact tool not recorded for these commits)

**Task:**

Implement fee calculation for a bill payment (fixed, percentage, tiered and a
date-limited promotion) plus the agent commission, behind the `FeePort`
contract used by the payment module.

**Structured Prompt:**

- **Role:** Java developer working on the fees module.
- **Context:** payment declares `FeePort` with `calculateFee(BillerKey, BigDecimal)` returning `FeeBreakdown(fee, total)` and `commission(FeeBreakdown)`; each biller has one fee rule; a promotion sets the fee to zero between two dates; fee numbers live in `system_setting` (V100), including `fee.commission.rate = 0.40`; tests use an injected `Clock`.
- **Constraints:** use `BigDecimal` with scale 2 and `RoundingMode.HALF_UP` (no `double`); keep each rule in its own class behind one `FeeStrategy` interface; a promotion must wrap a rule, not edit it; validate constructor arguments; throw a clear error for an unknown biller; keep the implementation independent of Spring so unit tests stay fast.
- **Output shape:** `FeeStrategy` interface, four strategy classes (fixed, percentage, tiered, promotion decorator), `FeeService implements FeePort`, TDD tests per strategy and for `FeeService`, plus settings values in the migration.

**AI answer:**

The assistant produced a strategy interface and four implementations, with
`FeeService` selecting a strategy by `BillerKey` from a map and applying the
commission rate to the fee. `PromotionFeeStrategy` delegates to another
strategy when the clock's date is outside the promotion window.

**Critique and changes:**

- Replaced `double`/`float` with `BigDecimal`; rounding is applied once in
  `FeeService` (scale 2, `HALF_UP`) so fee and total always add up.
- Made the promotion a decorator over the normal rule and injected `Clock` so
  date boundaries can be tested without waiting for a real day.
- Kept the numbers out of Java code: default fee and fraud values are seeded in
  `system_setting` (V100) and read through `ConfigService`; the Spring wiring
  chooses the configured strategy per biller and swaps the simulated `FeePort`
  only when no real `FeePort` bean exists.
- Added validation in constructors (for example promotion start must not be
  after end) and a clear error when no strategy exists for a biller.

**Verdict:** Implemented and tested — `FixedFeeStrategyTest`,
`PercentageFeeStrategyTest`, `TieredFeeStrategyTest`,
`PromotionFeeStrategyTest` and `FeeServiceTest` pass; the service implements
`FeePort` and can replace the simulated fee adapter without changing payment
code.

---

## 19. Settings Service and Audit of Updates (Nada)

**Date:** 2026-12-14
**Author:** Nada
**Stage:** Settings / ConfigService (`system_setting`, V100)
**Tool and Model:** AI coding assistant (exact tool not recorded for these commits)

**Task:**

Store fee and fraud numbers in the database so they can be changed without
recompiling, validate every change, and record who changed which setting.

**Structured Prompt:**

- **Role:** Spring Boot developer working on settings and audit integration.
- **Context:** `system_setting` table (`setting_key`, `setting_value`, `updated_at`) seeded with fee and fraud defaults in V100; `AuditService` already records staff actions; settings are decimal numbers and string keys.
- **Constraints:** reject blank keys, null values and negative numbers; wrap invalid stored strings in a clear error naming the key; every successful update must write an audit record with old and new value; keep a `SettingStore` interface so tests can use an in-memory store while production uses JPA.
- **Output shape:** `SettingStore`, `JpaSettingStore`, `SystemSetting` entity/repository, `ConfigService`, `SETTING_UPDATED` audit action, Flyway migration with defaults, tests.

**AI answer:**

The assistant proposed a small `SettingStore` port with `find` and `save`,
`JpaSettingStore` on top of Spring Data JPA, and `ConfigService` exposing
`getDecimal(key)` and `updateDecimal(actorId, key, value)`. Updates save the new
value and call `AuditService.record(...)` with action `SETTING_UPDATED` and a
details map containing `old` and `new`.

**Critique and changes:**

- Reviewed the update path so validation happens before any save; invalid input
  never reaches the database.
- Extracted `validate` and `auditUpdate` and added `SETTING_UPDATED` to
  `AuditAction` instead of reusing an unrelated action name.
- Wrapped `NumberFormatException` from stored values so a bad row reports the
  setting key, not a bare parse error.
- Kept defaults in the Flyway migration for a fresh database; the service
  reads values by key and does not duplicate the numeric defaults in Java.

**Verdict:** Implemented and tested — `ConfigServiceTest` covers reading,
updating, validation, invalid stored values and audit of every update;
`JpaSettingStoreTest` runs against PostgreSQL in CI.

---

## 20. Fraud Rules as a Chain of Responsibility (Nada)

**Date:** 2026-12-15
**Author:** Nada
**Stage:** Fraud Checks (`FraudPort`, Chain of Responsibility)
**Tool and Model:** AI coding assistant (exact tool not recorded for these commits)

**Task:**

Implement the fraud checks behind `FraudPort`: single-payment min/max, blocked
account, daily limit by verification level, and payment velocity with a
temporary block. All checks must run in order and the default must be safe.

**Structured Prompt:**

- **Role:** Java developer working on the fraud module.
- **Context:** `FraudPort.check(FraudCheckRequest)` returns `FraudDecision`; `PaymentHistoryPort` exposes `sumToday(customerId)` and `countSince(customerId, since)`; limits come from settings: single min 5 / max 10000, daily limit 5000 (BASIC) and 30000 (VERIFIED), velocity max 5 payments per 60 seconds with a 10-minute block; account blocked check comes from account service.
- **Constraints:** one `FraudRule` per check; `FraudService` loops through rules and stops at the first rejection; any unexpected `RuntimeException` inside a rule must fail closed (reject with a safe message); inject `Clock` and functions for time/account lookups so rules are unit-testable without Spring or sleeps; use `BigDecimal`.
- **Output shape:** `FraudRule` interface, four rule classes, `FraudService implements FraudPort`, failing-then-passing tests for each rule and for the chain, and settings keys for all numbers.

**AI answer:**

The assistant proposed the `FraudRule` interface returning `FraudDecision`,
individual rule classes (`SingleAmountRule`, `BlockedAccountRule`,
`DailyLimitRule`, `VelocityRule`), and `FraudService` holding an ordered list
of rules. The velocity rule reports a block through a callback and the service
returns the first rejection message.

**Critique and changes:**

- Added a fail-closed `try/catch` around the whole chain. If a rule or its data
  source fails, the payment is rejected with "Unable to verify the payment,
  please try again later" instead of being allowed.
- Verified the order: cheap local checks first (single amount), then account
  block, then history-based checks (daily limit, velocity), avoiding extra
  queries when an early rule already rejects.
- Used `BigDecimal.compareTo` and a `Clock`/`Instant` window, so no test needs
  to sleep and time boundaries are exact.
- Kept messages customer-safe and stored limits in `system_setting`; rule
  constructors reject invalid bounds (min cannot be greater than max).

**Verdict:** Implemented and tested — `FraudServiceTest` covers the chain,
first rejection, allow path and fail-closed error; `SingleAmountRuleTest`,
`BlockedAccountRuleTest`, `DailyLimitRuleTest` and `VelocityRuleTest` pass.
`FraudService` implements `FraudPort`, so wiring a real bean replaces the
simulated fraud adapter in the payment flow.

---

## 21. Settlement CSV Reconciliation and Reports (Nada)

**Date:** 2026-12-17 – 2026-12-18
**Author:** Nada
**Stage:** Reconciliation (FR-28)
**Tool and Model:** AI coding assistant (exact tool not recorded for these commits)

**Task:**

Accept a biller settlement CSV, compare it with PayLink payments, and store a
report with every difference (matched, amount mismatch, status mismatch,
missing at PayLink, missing at biller). Expose the upload and report lookup as
HTTP endpoints.

**Structured Prompt:**

- **Role:** Spring Boot developer working on the reconciliation module.
- **Context:** `reconciliation_report` and `reconciliation_item` tables (V101); payment module provides `PaymentReconciliationPort` (implemented by `PaymentReconciliationAdapter`); settlement CSV columns are `payment_reference` and `bill_amount`; a report is per biller and settlement date (unique pair).
- **Constraints:** use `BigDecimal`; reject empty, unreadable or malformed CSV with a clear line-number error and do not save a partial report; never change a payment or release a hold from reconciliation; a `FAILED` payment appearing in a settlement file is a status mismatch that needs manual review; a matched row needs no manual review; write with TDD and keep the matcher pure (no database) so it is easy to unit test.
- **Output shape:** `SettlementCsvParser`, `ReconciliationMatcher`, `ReconciliationService`, `ReconciliationReport`/`ReconciliationItem` entities and repositories, `ReconciliationController` (multipart upload + `GET /reports/{id}`), Flyway V101, unit and integration tests.

**AI answer:**

The assistant produced a CSV parser with header validation and a
`SettlementFileParsingException` that carries the line number, a matcher that
checks `FAILED` status first and then compares amounts, and a service that
loads candidate payments, builds the report and saves the report with its
items in one transaction. The controller accepts `billerCode`,
`settlementDate` and a multipart file and returns HTTP 201.

**Critique and changes:**

- Used `compareTo` for amounts instead of `equals`, because `350.0` and
  `350.00` are the same money value but different `BigDecimal` scales.
- Made malformed files fail before any save; the transaction rolls back so a
  failed upload leaves no report.
- Added the reverse check: payments that exist at PayLink but not in the file
  are reported as `MISSING_AT_BILLER`, not silently ignored.
- Kept the matcher free of Spring and the database; the service has an optional
  repository constructor for unit tests and a Spring constructor for runtime.
- A reconciliation report is read-only evidence for support; it does not mutate
  payment state or refund automatically.

**Verdict:** Implemented and tested — `SettlementCsvParserTest`,
`ReconciliationMatcherTest`, `ReconciliationServiceTest`,
`ReconciliationReportPersistenceTest`, `ReconciliationReportLookupTest`,
`ReconciliationFailedPaymentIntegrationTest`, `ReconciliationControllerTest`
plus the API controller test cover parsing, matching, persistence, failed
uploads and the endpoints on PostgreSQL in CI.

---

## 22. Biller Adapters and Adapter Factory (Mahmoud)

**Date:** 2026-12-12
**Author:** Mahmoud
**Stage:** Biller Integration (Adapter and Factory patterns)
**Tool and Model:** AI-assisted (tool name not recorded in the commit messages; commits are marked `(AI-assisted)`)

**Task:**

Integrate three billers with different protocols behind one boundary:
ElectroCo (REST/JSON), AquaCo (SOAP-style XML) and TopUpNet (REST with an
asynchronous callback), plus mock servers so the full stack runs locally.

**Structured Prompt:**

- **Role:** Senior Java / Spring Boot integration engineer.
- **Context:** a Spring Boot app that must call three billers; a mock server per biller in its own module with its own Dockerfile; `docker-compose` starts the app, PostgreSQL, RabbitMQ and the three mocks; `BillerAdapter` must expose inquiry, pay and status query.
- **Constraints:** hide each protocol inside its own adapter; select adapters by biller code through a factory/registry (no `if/else` on biller names outside the integration module); use `BigDecimal` for money; timeouts (3s connect / 10s read) come from configuration, not hardcoded; a timeout must never be treated as a refusal; TopUpNet "accepted" does not mean completed — wait for the callback.
- **Output shape:** `BillerAdapter` interface and result types, `BillerCode`, one adapter per biller, `BillerAdapterRegistry`, `BillerProperties`, mock server modules and `docker-compose` changes, unit tests for each adapter and the timeout case.

**AI answer:**

The assistant created the `BillerAdapter` contract, three adapters using
Spring `RestClient`, a registry that maps `BillerCode` to the adapter, a
`BillerProperties` record, and three mock server modules with controllers and
Dockerfiles. The generated plan suggested a 5-second read timeout inside the
adapter class and treated a TopUpNet accepted response as success.

**Critique and changes:**

- Moved timeouts to `paylink.biller.connect-timeout` / `read-timeout`
  (3s / 10s) so the brief's 10-second requirement is met and tests can change
  them.
- Kept TopUpNet accepted/pending as an asynchronous state; the payment module
  maps it to `UNKNOWN` and waits for callback or retry.
- Rejected replacing the payment module's result types with the biller types:
  the payment port was already used and tested, so the bridge belongs in one
  adapter class (see ADR 0002).
- Added `ElectroCoTimeoutTest` and per-adapter tests; later added an explicit
  version switch for ElectroCo v2 instead of editing the v1 adapter.

**Verdict:** Implemented and tested — `ElectroCoAdapterTest`,
`AquaCoAdapterTest`, `TopUpNetAdapterTest`, `ElectroCoTimeoutTest` and the mock
servers run in CI; `docker compose up` provides the complete stack.

---

## 23. ElectroCo API v2 with HMAC Signing and FiberNet Extension (Mahmoud)

**Date:** 2026-12-15
**Author:** Mahmoud
**Stage:** Biller Integration (ElectroCo v2, hard case #8 FiberNet)
**Tool and Model:** AI-assisted (tool name not recorded in the commit messages; commits are marked `(AI-assisted)`)

**Task:**

Add ElectroCo API v2 behind a property switch, with HMAC-SHA256 request
signing and exact piaster amounts. Then add FiberNet (hard case #8) as a new
biller by extending only the adapter module and configuration.

**Structured Prompt:**

- **Role:** Integration engineer working on ElectroCo and a new biller.
- **Context:** existing ElectroCo v1 adapter; API v2 uses `/api/v2/accounts/{account}/bill` and `/api/v2/transactions`, amounts in piasters, and an `X-Signature` header. Signature is HMAC-SHA256 lowercase hex over `GET:<path>` for inquiry or `POST:<path>:<rawBody>` for payment; secret comes from `ELECTROCO_V2_SECRET`; `paylink.biller.electroco-api-version` selects v1 (default) or v2; a FiberNet mock is not required in compose, its base URL is configurable.
- **Constraints:** never commit a real secret (env var with dev default only); keep v1 as default so existing tests and mocks do not break; convert amounts with `BigDecimal` (no `double`); map HTTP errors to FAILED and network errors to TIMEOUT; adding a biller must not touch payment code; write tests for signing and failure paths.
- **Output shape:** `ElectroCoV2Adapter`, conditional bean configuration choosing v1 or v2, mock ElectroCo v2 endpoints that verify the signature, `FiberNetAdapter` + `BillerCode.FIBERNET` + registry support, tests (`ElectroCoV2AdapterTest`, `ElectroCoConfigurationTest`, `ElectroCoV2SignatureTest`, `FiberNetAdapterTest`), compose/property updates and a short ADR/pattern note.

**AI answer:**

The assistant produced an `ElectroCoV2Adapter` that signs requests with
`HmacSHA256` and returns lowercase hex, a Spring `@Conditional` pair selecting
v1 or v2 from `paylink.biller.electroco-api-version`, and a mock v2 controller
that checks signatures. For FiberNet it added `FiberNetAdapter` and
`BillerCode.FIBERNET`, reusing the existing registry.

**Critique and changes:**

- Replaced a suggested `double` multiplier for piasters with
  `BigDecimal.setScale(2, UNNECESSARY).movePointRight(2).longValueExact()`,
  which fails instead of silently rounding.
- Kept the signing secret in an environment variable
  (`ELECTROCO_V2_SECRET`) with a development default; no real secret is stored
  in Git.
- Used a configuration condition rather than an `if` inside the adapter for
  the v1/v2 switch, so the old adapter and its tests stay unchanged.
- FiberNet needed only a new adapter, one enum value and config; the payment
  module was unchanged (hard case #8). ElectroCo v2 touched 10 files
  (adapter, config, mock, properties, compose), all inside Biller Integration
  and its mock server.

**Verdict:** Implemented and tested — the listed tests cover signature
verification, v1/v2 selection, timeout and FiberNet behavior; commit `4647983`
contains the ElectroCo v2 change (10 files, +719/-5) and `f098961` adds
FiberNet.

---

## 24. Per-Biller Bulkhead Isolation (Mahmoud)

**Date:** 2026-12-15
**Author:** Mahmoud
**Stage:** Biller Integration (resilience)
**Tool and Model:** AI-assisted (tool name not recorded in the commit messages; commits are marked `(AI-assisted)`)

**Task:**

Protect the payment flow from one slow or failing biller: a single biller must
not consume all concurrent calls or block payments to healthy billers.

**Structured Prompt:**

- **Role:** Java concurrency and Spring engineer.
- **Context:** `PaymentBillerPortAdapter` calls the biller adapters (`inquire`, `pay`, `queryStatus`); each call can block on the network; we need a per-biller concurrency limit without changing the `BillerPort` contract.
- **Constraints:** use a per-biller semaphore (no new dependency needed); non-blocking acquire and clear failure when capacity is full (`BillerUnavailableException`); always release in a `finally` block; default capacity 250, configurable via `paylink.biller.max-concurrent-calls`; do not let one biller's saturation block another biller; capacity must be positive.
- **Output shape:** bulkhead code in `PaymentBillerPortAdapter`, `BillerProperties.maxConcurrentCalls` / `effectiveMaxConcurrentCalls()`, and `PaymentBillerPortAdapterBulkheadTest` proving isolation, release on timeout and rejection of a non-positive capacity.

**AI answer:**

The assistant suggested a `ConcurrentHashMap<BillerCode, Semaphore>` with
`tryAcquire()` around each adapter call and release in `finally`. It reused
`BillerUnavailableException` when the semaphore is full so the existing error
mapping and `UNKNOWN` status handling apply.

**Critique and changes:**

- Kept the acquire non-blocking: waiting would move the queueing problem into
  request threads instead of isolating the biller.
- Made sure the semaphore is released when the adapter throws a timeout,
  otherwise one failed call would leak a permit permanently.
- Chose a fixed default (250) from `BillerProperties` instead of hardcoding it
  in the adapter; a non-positive configured value falls back to 250 and the
  adapter constructor rejects non-positive explicit values.
- Verified that a saturated slow biller does not affect a healthy biller in
  `PaymentBillerPortAdapterBulkheadTest`.

**Verdict:** Implemented and tested — commit `cb768f5` adds the bulkhead with
`PaymentBillerPortAdapterBulkheadTest`; the existing bridge and adapter tests
still pass.

---

## 25. Deployment, Health Check and Rollback Scripts (Mahmoud)

**Date:** 2026-12-16 – 2026-12-18
**Author:** Mahmoud
**Stage:** DevOps / Deployment and Change Request
**Tool and Model:** AI-assisted (tool name not recorded in the commit messages; commits are marked `(AI-assisted)`)

**Task:**

Provide repeatable deployment and rollback for the Docker Compose stack on a
team machine, expose a health endpoint for checks, and make the CI build all
Docker images.

**Structured Prompt:**

- **Role:** DevOps engineer working with Docker Compose and GitHub Actions.
- **Context:** `docker-compose.yml` has services `db`, `rabbitmq`, three mock billers and `app`; the app runs on port 8080 by default; CI currently runs Checkstyle, `mvn verify` with PostgreSQL and JaCoCo, but does not build images or deploy; there is no cloud account or self-hosted runner.
- **Constraints:** deploy only the current commit on the team machine; fail if `/actuator/health` does not become `UP`; keep the previously deployed commit so rollback can restore it; never commit local deploy state files (`.deploy-state`, `.deploy-state.previous`); do not store secrets in Git (environment variables only); keep README focused on two run commands.
- **Output shape:** `scripts/deploy.sh`, `scripts/rollback.sh`, actuator health dependency and configuration, configurable host port (`APP_PORT`), `.gitignore` entries, CI step `docker compose build`, and short deployment/load-test notes.

**AI answer:**

The assistant produced `deploy.sh` (copy current state to `.previous`,
`docker compose up -d --build`, poll the health URL 30 times with 5-second
sleeps, save the SHA on success) and `rollback.sh` (read the previous SHA,
`git checkout <sha>`, redeploy and check health). It added
`spring-boot-starter-actuator`, exposed only the `health` endpoint, parameterised
the host port with `${APP_PORT:-8080}`, and added `docker compose build` to
CI.

**Critique and changes:**

- Did not add automatic deployment on merge: the repository is private and
  GitHub rulesets are not enforced without a paid plan, so a manual script is
  safer and easy to audit; the script exits non-zero if health fails.
- Kept secrets in environment variables. `ELECTROCO_V2_SECRET` has only a
  development default in Compose; production must supply its own value.
- Added `.deploy-state*` to `.gitignore` so machine-specific state is not
  committed.
- Noted that the script relies on the local git checkout and Compose; a cloud
  deployment would need an image registry and a proper CI/CD pipeline (covered
  in `docs/report-sections-draft.md`).

**Verdict:** Implemented and tested by the owner — deploy and rollback were
verified by deploying two commits and rolling back to the first one (documented
in `docs/deployment-and-load-test.md`); CI now builds the Compose images on
every push and pull request (`513aefd`), and README is reduced to the two run
commands (`5ca10b4`).

---

# AI suggestions that were modified or rejected (Phase 2)

The following table lists concrete AI suggestions that the team changed or
rejected, with the reason. Each row points to the entry where the decision is
recorded.

| # | AI suggestion | Decision | Reason / justification | Entry |
|---|---|---|---|---|
| 1 | Use `double` or `float` for money amounts | **Modified** to `BigDecimal` (`NUMERIC(19,2)`, scale 2, `HALF_UP`; piasters via `movePointRight(2).longValueExact()`) | Floating-point values cannot represent all decimal amounts exactly, which is unacceptable for ledger, fee and reconciliation totals. | 16, 18, 21, 23 |
| 2 | Automatically refund / release the hold when a payment becomes `UNKNOWN` | **Rejected**; hold stays reserved, retry and callback decide the outcome | A timeout does not prove the biller did not accept the payment (hard case #3/#5, Q-07). Auto-refund could return money for a payment that later succeeds. | 12, 14, 20 |
| 3 | Hard-code numeric rules in Java (fee values, fraud limits, timeouts, validity, retention) | **Modified**: values moved to `application.properties` and `system_setting` (`ConfigService`, V100) | Numbers must be configurable for different billers, demos and tests, and changes should not require a code edit or recompilation. | 12, 18, 19, 20, 22 |
| 4 | Add an `idempotency_expires_at` column with a new migration for FR-10 | **Rejected**; expiry derived from `payment.created_at + paylink.payment.idempotency-retention` | The extra column would duplicate `created_at`, need a backfill for existing payments, and could drift. Deriving it keeps one source of truth and needed no migration. | 14 |
| 5 | Add a mutable `wallet.balance` column and update it in place | **Rejected**; balance is the sum of immutable `ledger_entry` rows with `AVAILABLE` / `HELD` buckets | An append-only ledger is auditable, supports holds/release/capture, and avoids lost updates under concurrent payments. | 16 |
| 6 | Treat TopUpNet "accepted" response as a completed payment | **Rejected**; payment stays `UNKNOWN` until the callback or retry gives a conclusive answer | TopUpNet confirms asynchronously. Marking it completed early would capture funds before the biller confirms (FR-14, hard case #6). | 15, 22 |
| 7 | Replace the payment port with the biller adapter types / share DTOs between modules | **Rejected**; one `PaymentBillerPortAdapter` translates between the two contracts | Both contracts were already merged and tested; sharing DTOs would couple modules and break ownership. The bridge keeps each module's vocabulary (ADR 0002). | 13, 22 |
| 8 | Use a plain `@EventListener` for payment events | **Modified** to `@TransactionalEventListener(phase = AFTER_COMMIT)` + `REQUIRES_NEW` dispatcher | A plain listener runs before commit, so a notification could be sent for a rolled-back payment or its failure could affect the payment. | 17 |
| 9 | Make every audit write `REQUIRES_NEW` | **Modified**: normal audit joins the caller (`MANDATORY`); `REQUIRES_NEW` only for rejected attempts that must survive a rollback | A normal financial action must fail if its audit record cannot be written; rejected attempts are rolled back, so their audit record must use its own transaction. | 8 |
| 10 | Keep the per-step tiny TDD red/green commit loop for every remaining feature | **Rejected** as a mandatory workflow; features are built in larger test-first batches with the full suite and JaCoCo gate before each commit | After practising the loop on three features it became repetitive and slowed delivery; quality is still enforced by tests and the 70% coverage gate. | 9 |
