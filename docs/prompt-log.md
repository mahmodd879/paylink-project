# PayLink – Phase 1 Prompt Log

This document records how AI tools were used throughout Phase 1 of the PayLink project. It includes the prompts or prompt summaries, generated suggestions, issues identified during review, improvements, and the team's evaluation of the AI outputs.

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

# PayLink – Phase 2 Prompt Log (Hafsa: Accounts & Wallet, Ledger, Holds, Top-up, Audit, Notifications, Quality)

Every AI suggestion below was run against the real test suite (PostgreSQL)
before being committed. Commits with mostly AI-written code carry a
`Co-Authored-By: Claude Sonnet 5.5` trailer.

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

**Prompt Summary:**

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

**Prompt Summary:**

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

**Prompt Summary:**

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

**Prompt Summary:**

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
