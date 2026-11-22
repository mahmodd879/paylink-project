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
