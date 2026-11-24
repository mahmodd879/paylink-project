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

## 4. Requirements and NFRs, FR-6 to FR-12 (Member 2)

**Date:** 2026-11-23
**Author:** Member 2 - Nada
**Stage:** Requirements
**Tool and Model:** Claude Sonnet 5.5

**Task:**

Write user stories for FR-6 to FR-12 and six measurable non-functional requirements (NFRs) for the PayLink project.

**Initial Prompt Summary:**

Gave Claude the team's Phase 1 guide, which summarizes the project but does not include the full project brief, and asked for the user stories for FR-6 to FR-12 and six measurable NFRs, each with a way to prove it.

**Summary of Initial AI Answer:**

Claude suggested a table of six NFRs with example numbers, including 80% test coverage and a p95 bill inquiry time under 2 seconds. It stated that the numbers were examples and should be adjusted against the brief.

**Issue Identified During Review:**

The example numbers did not match the project brief, because the AI did not have the full brief when it produced them.

The brief requires at least 70% line coverage on domain logic and 100 payments per second sustained for 1 minute.

**Improved Prompt Summary:**

Uploaded the full project brief and asked Claude to:

1. Use only numbers that appear in the brief.
2. Follow the style and priorities of Person 1's `requirements.md`.
3. Mark every assumption it makes.

**Summary of Improved AI Answer:**

Claude rewrote the NFRs using the quality table in the brief and wrote seven user stories (US-06 to US-12) with Must priority, matching the priority table in `requirements.md`. It marked its own assumptions as team assumptions: 5-minute inquiry validity, 24-hour idempotency key retention, and a 1% error limit for the performance test.

**Verdict:** Fixed — every NFR number was checked against section 3.3 of the brief and every priority against Person 1's table. The marked assumptions still require team confirmation.

---

## 5. ER Diagram (Member 2)

**Date:** 2026-11-23
**Author:** Member 2 - Nada
**Stage:** Database Design
**Tool and Model:** Claude Sonnet 5.5

**Task:**

Create the database ER diagram for PayLink using PlantUML.

**Initial Prompt Summary:**

Asked Claude to generate an ER diagram for the PayLink wallet backend with these constraints: no balance column (balances are sums of ledger entries), exact decimal types for money, at least 10 tables, and fees and limits stored in configuration tables.

**Summary of Initial AI Answer:**

Claude generated a diagram of about 24 tables, with idempotency in a separate table, a `refund` table, and the agent commission as a column in `payment`.

**Issue Identified During Review:**

Comparing the diagram with Person 1's Domain Class Diagram showed inconsistencies:

- No TopUp table and no Commission table.
- `refund` instead of RefundRequest.
- No AccountHolder parent for Customer and Agent.
- Some attribute names were different.

The review also found items missing from the Domain Class Diagram itself, which were reported to Person 1: fee fields on BillInquiry, a FEE_INCOME ledger type, a `blockedUntil` field, the `Hold.releasedAt` name, and classes for notifications, the audit log, and fees.

**Improved Prompt Summary:**

Gave Claude Person 1's Domain Class Diagram and Payment State Diagram and asked it to align the ER diagram with their names, enumerations, and relationships.

**Summary of Improved AI Answer:**

Claude added the `account_holder`, `topup`, and `commission` tables, renamed `refund` to `refund_request`, moved the idempotency key into the `payment` table, and aligned names with the domain class. The final diagram has 25 tables.

**Verdict:** Fixed — I compared the table names and payment states with Person 1's diagrams and checked the rendered image. The ER diagram is now consistent with the Domain Class Diagram and the Payment State Diagram.

---

## 6. Requirements and User Stories, FR-22 to FR-28 (Member 4)

**Date:** 2026-11-24
**Author:** Member 4 - Mahmoud
**Stage:** Requirements
**Tool and Model:** Gemini

**Task:**

Draft and refine user stories with testable acceptance criteria for functional requirements FR-22 to FR-28 in `docs/requirements.md`.

**Initial Prompt Summary:**

Provided the team's Phase 1 summary and requested initial draft structures for seven user stories (`US-22` to `US-28`) covering notifications, retry limits, dynamic fees/limits, audit logging, daily reconciliation, refund requests, and daily operational totals.

**Summary of Initial AI Answer:**

The AI generated a preliminary outline but lacked the exact requirement wording and priority levels from the official project brief, requiring manual verification before drafting full acceptance criteria.

**Issue Identified During Review:**

During my review of the initial output against the project brief and Person 1's `requirements.md`, I identified several details that needed correction:
- Ensuring `Completed` remains a final payment state when handling refund requests in `FR-27` (aligned with `Q-06` in `requirements.md`).
- Explicitly specifying that held funds are released upon payment failure in `FR-22`.
- Removing formatting artifacts and matching the exact `Given/When/Then` structure and MoSCoW priorities (`Must`, `Should`, `Could`) established in Section 5.

**Improved Prompt Summary:**

Supplied the exact functional requirements table (`FR-22` to `FR-28`) from the project brief along with the formatting conventions from `requirements.md` to generate clean Markdown drafts matching the team's template.

**Summary of Improved AI Answer:**

The AI check the clean drafts for `US-22` to `US-28` following the repository's template, which I then reviewed, adjusted for consistency with the team's decisions, and integrated into `docs/requirements.md`.

**Verdict:** Fixed — manually verified every acceptance criterion against the project brief and Person 1's prioritization table before committing to `docs/requirements.md`.
