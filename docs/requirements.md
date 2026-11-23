# Requirements

## 1. Problem Summary

PayLink is a digital payment company that provides customers with a convenient way to pay utility bills, including electricity, water, mobile top-ups, and internet services, through their digital wallets.

The project aims to develop a backend system responsible for managing customer accounts, digital wallets, bill inquiries, payment processing, service fees, and agent commissions. The system integrates with external billers, each of which may use a different communication protocol and payment process.

The primary challenge is ensuring that all financial transactions are processed accurately, securely, and reliably. The system must prevent duplicate payments and negative wallet balances, handle biller failures and timeouts, and ensure that reserved funds are only charged or refunded when the payment outcome is known.

Additionally, PayLink must maintain accurate financial records through a ledger, support payment notifications, and reconcile its transactions against daily settlement files received from billers.

The system is designed using a modular and extensible approach, allowing new billers and services to be integrated without modifying the existing payment processing logic.



## 2. Stakeholders

The PayLink system involves several stakeholders who interact with the system directly or are affected by its operations.

To better understand their responsibilities, stakeholders are classified into primary and supporting groups.

### 2.1 Primary Stakeholders

These stakeholders directly use the system or interact with its core functionalities.

**1. Customers (External)**

- Register and manage their PayLink accounts.
- View available and held wallet balances.
- Inquire about bills and make payments.
- View transaction history and receive payment notifications.

**2. Agents (External)**

- Perform bill payments on behalf of customers through agent terminals.
- Receive commissions for successfully completed transactions.
- Assist customers with cash-based wallet operations.

**3. Administrators (Internal)**

- Add, edit, enable, and disable billers and their services.
- Configure service fees and payment limits.
- Manage system settings and operational configurations.

**4. Support Employees (Internal)**

- Search for payments using their unique references.
- Investigate failed, pending, or problematic transactions.
- Block and unblock customer accounts.
- Review and handle refund requests according to the system's approval process.

### 2.2 Supporting Stakeholders

These stakeholders support PayLink's operations, provide external services, or are affected by its financial and technical performance.

**5. Billers (External)**

Examples include ElectroCo, AquaCo, TopUpNet, and NetCo.

- Provide bill inquiry and payment services.
- Receive and process payment requests.
- Send payment confirmations or failure responses.
- Provide settlement information for daily reconciliation.

**6. Finance Team (Internal)**

- Monitor service fee revenue and agent commissions.
- Review financial records and ledger entries.
- Analyze reconciliation reports and investigate financial discrepancies.

**7. PayLink Management (Internal)**

- Monitor business performance and transaction volumes.
- Track revenue, service quality, and operational costs.
- Ensure that the system meets business objectives.

**8. Development and Operations Team (Internal)**

- Develop and maintain the PayLink backend.
- Deploy and monitor application services.
- Ensure system availability, performance, and reliability.

**9. Notification Providers (External)**

- Deliver SMS and other notifications to customers.
- Provide delivery status where supported.
- Support notification retries in case of temporary failures.

**10. Regulatory Authorities (External)**

- Oversee compliance with applicable financial regulations.
- Ensure appropriate protection and handling of customer funds.
- Monitor financial transparency and transaction accountability.

### 2.3 Stakeholder Considerations

The system must address the different needs of its stakeholders while maintaining financial accuracy, security, and operational reliability.

The following considerations guide the system design:

- **Financial Integrity:** Customer funds must be protected, wallet balances must remain accurate, and agent commissions must be correctly calculated and recorded.
- **Transaction Reliability:** Billers must receive correct payment requests, and the system must handle failures, timeouts, and duplicate requests safely.
- **Operational Management:** Administrators and support employees must have the necessary capabilities to manage services and investigate transaction issues.
- **Financial Transparency:** Financial records must support auditing, settlement, and reconciliation.
- **Service Availability:** The system must remain reliable even when external billers or notification providers experience temporary failures.
- **Regulatory Compliance:** Financial operations must maintain appropriate records and follow applicable regulatory requirements.



## 3. Functional Requirements — User Stories

This section translates the assigned functional requirements into user stories with testable acceptance criteria using the Given/When/Then format.

### 3.1 US-01: Customer Registration

**Requirement:** FR-1  
**Priority:** Must

**User Story:**

As a customer, I want to register an account so that I can access PayLink services.

**Acceptance Criteria:**

**AC-01: Successful Registration**

- **Given** a customer provides valid registration information.
- **When** the customer submits the registration request.
- **Then** the system creates a new customer account with a Basic verification level.

**AC-02: Invalid Registration Information**

- **Given** a customer provides missing or invalid required information.
- **When** the customer submits the registration request.
- **Then** the system rejects the registration and returns an appropriate validation error.

### 3.2 US-02: Verification Upgrade

**Requirement:** FR-2  
**Priority:** Should

**User Story:**

As a customer, I want to upgrade my account to Verified so that I can benefit from a higher daily payment limit.

**Acceptance Criteria:**

**AC-01: Successful Verification Upgrade**

- **Given** a customer has a Basic verification level and their verification upgrade is approved.
- **When** the verification level is updated.
- **Then** the system changes the customer's verification level to Verified and applies the 30,000 EGP daily payment limit.

**AC-02: Unapproved Verification Upgrade**

- **Given** a customer's verification upgrade has not been approved.
- **When** the system processes the verification status.
- **Then** the customer's verification level remains Basic and the daily payment limit remains 5,000 EGP.

### 3.3 US-03: View Wallet Balance and Transaction History

**Requirement:** FR-3  
**Priority:** Must

**User Story:**

As a customer, I want to view my wallet balance and transaction history so that I can track my available funds, held funds, and previous transactions.

**Acceptance Criteria:**

**AC-01: View Wallet Balances**

- **Given** an authenticated customer has a wallet.
- **When** the customer requests their wallet balance.
- **Then** the system displays both the available balance and the held balance.

**AC-02: View Transaction History**

- **Given** an authenticated customer has recorded wallet transactions.
- **When** the customer requests their transaction history.
- **Then** the system displays the customer's recorded transactions.

### 3.4 US-04: Wallet Top-up

**Requirement:** FR-4  
**Priority:** Must

**User Story:**

As a customer, I want to top up my wallet using a simulated card payment or agent cash so that I can add funds to my wallet and make future payments.

**Acceptance Criteria:**

**AC-01: Card Top-up**

- **Given** a customer submits a valid top-up request using a simulated card.
- **When** the simulated card payment is successful.
- **Then** the system credits the requested amount to the customer's available wallet balance.

**AC-02: Agent Cash Top-up**

- **Given** a customer requests a wallet top-up through an agent.
- **When** the agent cash transaction is successfully confirmed.
- **Then** the system credits the requested amount to the customer's available wallet balance.

**AC-03: Failed Top-up**

- **Given** a top-up transaction fails.
- **When** the system processes the failed transaction.
- **Then** the wallet balance remains unchanged.

### 3.5 US-05: Ledger Management

**Requirement:** FR-5  
**Priority:** Must

**User Story:**

As a finance team member, I want every wallet balance movement to be recorded in the ledger so that wallet balances can be calculated accurately and financial transactions can be traced.

**Acceptance Criteria:**

**AC-01: Record Balance Movements**

- **Given** a wallet balance is changed by a financial transaction.
- **When** the transaction is successfully recorded.
- **Then** the system creates a corresponding ledger entry for that balance movement.

**AC-02: Calculate Wallet Balance**

- **Given** a wallet has multiple ledger entries.
- **When** the system calculates the wallet balance.
- **Then** the balance is calculated using the recorded ledger entries instead of directly overwriting the balance.

**AC-03: Preserve Ledger History**

- **Given** a new financial transaction occurs.
- **When** the system records its effect on the wallet.
- **Then** the system creates a new ledger entry without modifying or deleting previous entries.

### 3.6 US-13: Payment Timeout and Retry Handling

**Requirement:** FR-13
**Priority:** Must

**User Story:**

As a customer, I want the system to handle payment timeouts and retry the payment inquiry so that I can receive an accurate payment status without losing my reserved funds.

**Acceptance Criteria:**

**AC-01: Payment Timeout**

- **Given** a payment request has been sent to a live biller and no response is received within 10 seconds.
- **When** the payment request times out.
- **Then** the system changes the payment status to Unknown and keeps the funds held in the wallet.

**AC-02: Retry Unknown Payment**

- **Given** a payment has an Unknown status.
- **When** the scheduled retry attempts become due.
- **Then** the system re-queries the biller up to 3 times, after 1, 5, and 15 minutes respectively.

**AC-03: Retry Attempts Exhausted**

- **Given** a payment remains Unknown after all 3 retry attempts.
- **When** the final retry does not provide a conclusive result.
- **Then** the system keeps the payment Unknown and waits for reconciliation without automatically refunding the held funds.

### 3.7 US-14: Asynchronous Payment Callbacks

**Requirement:** FR-14
**Priority:** Must

**User Story:**

As a PayLink system, I want to accept asynchronous payment callbacks from TopUpNet and ignore duplicate callbacks so that payment statuses are updated accurately without processing the same callback more than once.

**Acceptance Criteria:**

**AC-01: Process Payment Callback**

- **Given** a payment request has been accepted by TopUpNet.
- **When** the system receives an asynchronous callback indicating success or failure.
- **Then** the system updates the payment status according to the callback result.

**AC-02: Ignore Duplicate Callback**

- **Given** the system has already processed a callback for a payment.
- **When** the same callback is received again.
- **Then** the system ignores the duplicate callback and logs it without processing it again.

### 3.8 US-15: Multiple Biller Integrations

**Requirement:** FR-15
**Priority:** Must

**User Story:**

As a PayLink system, I want to integrate with multiple billers using their different communication protocols and formats so that customers can pay bills through different service providers.

**Acceptance Criteria:**

**AC-01: Support Required Billers**

- **Given** customers need to pay electricity, water, and mobile bills.
- **When** the system processes requests for these services.
- **Then** the system supports ElectroCo, AquaCo, and TopUpNet integrations.

**AC-02: Handle Different Biller Formats**

- **Given** each biller uses a different communication protocol and data format.
- **When** the system sends requests to or receives responses from a biller.
- **Then** the system handles ElectroCo using REST/JSON, AquaCo using SOAP-style XML over HTTP, and TopUpNet using REST/JSON with asynchronous callbacks.

**AC-03: Optional NetCo Integration**

- **Given** the system is configured to support NetCo.
- **When** NetCo batch processing is enabled.
- **Then** the system supports submitting daily payment CSV files and processing the result files received the following morning.

### 3.9 US-16: Service Fees and Promotions

**Requirement:** FR-16
**Priority:** Must

**User Story:**

As a customer, I want the system to calculate service fees according to the biller type and applicable promotion period so that I am charged the correct payment amount.

**Acceptance Criteria:**

**AC-01: Calculate Standard Service Fees**

- **Given** a customer makes a payment outside a promotion period.
- **When** the system calculates the service fee.
- **Then** the system applies the following rules:
    - Electricity and water: Fixed fee of 2.50 EGP.
    - Mobile top-up: 1.5% of the amount, with a minimum fee of 1 EGP.
    - Internet: 2 EGP for payments up to 200 EGP and 4 EGP for payments above 200 EGP.

**AC-02: Apply Promotion Period**

- **Given** a customer makes a payment to the biller selected for an active promotion.
- **When** the payment date falls within the configured promotion start and end dates.
- **Then** the system applies a service fee of 0 EGP for that biller.

### 3.10 US-17: Agent Payments and Commission

**Requirement:** FR-17
**Priority:** Should

**User Story:**

As an agent, I want to make bill payments on behalf of customers and earn a commission so that I can provide payment services and receive compensation for successful transactions.

**Acceptance Criteria:**

**AC-01: Agent Payment**

- **Given** an agent submits a valid payment request on behalf of a customer.
- **When** the system processes the payment request.
- **Then** the system processes the payment using the customer's wallet.

**AC-02: Calculate and Credit Commission**

- **Given** an agent-assisted payment is successfully completed.
- **When** the system calculates the agent's commission.
- **Then** the system calculates 40% of the service fee and credits it to the agent's wallet.

### 3.11 US-18: Payment Limits

**Requirement:** FR-18
**Priority:** Must

**User Story:**

As a customer, I want the system to validate single-payment and daily payment limits so that payments exceeding the allowed limits are rejected with a clear explanation.

**Acceptance Criteria:**

**AC-01: Validate Single-Payment Limits**

- **Given** a customer submits a payment below 5 EGP or above 10,000 EGP.
- **When** the system validates the payment amount.
- **Then** the system rejects the payment and provides a clear reason.

**AC-02: Validate Daily Payment Limits**

- **Given** a customer submits a payment that exceeds their applicable daily payment limit.
- **When** the system validates the customer's total daily payments.
- **Then** the system rejects the payment if the limit exceeds 5,000 EGP for Basic accounts or 30,000 EGP for Verified accounts, and provides a clear reason.

### 3.12 US-19: Payment Velocity Checks and Account Blocking

**Requirement:** FR-19
**Priority:** Should

**User Story:**

As a PayLink system, I want to monitor the number of payments made by each account within a specific time period so that accounts exceeding the allowed payment frequency are temporarily blocked.

**Acceptance Criteria:**

**AC-01: Exceed Payment Frequency Limit**

- **Given** an account makes more than 5 payments within 60 seconds.
- **When** the system detects that the payment frequency limit has been exceeded.
- **Then** the system blocks the account for 10 minutes.

### 3.13 US-20: Support Payment Search and History

**Requirement:** FR-20
**Priority:** Must

**User Story:**

As a support employee, I want to search for a payment using its unique reference so that I can review its complete history and investigate payment issues.

**Acceptance Criteria:**

**AC-01: Search Payment by Reference**

- **Given** a support employee provides a payment reference.
- **When** the employee searches for the payment.
- **Then** the system retrieves the matching payment and displays its full history.

### 3.14 US-21: Support Account Blocking and Unblocking

**Requirement:** FR-21
**Priority:** Should

**User Story:**

As a support employee, I want to block and unblock customer accounts so that I can manage account access when necessary.

**Acceptance Criteria:**

**AC-01: Block Account**

- **Given** a support employee selects an account that is not blocked.
- **When** the employee submits a block request.
- **Then** the system blocks the selected account.

**AC-02: Unblock Account**

- **Given** a customer account is currently blocked.
- **When** a support employee submits an unblock request.
- **Then** the system unblocks the selected account.





## 4. Questions, Ambiguities, and Decisions

During the requirements analysis, several details were identified as unclear or insufficiently specified in the project brief. The following questions and proposed decisions are documented to establish a consistent understanding of the system.

| ID | Area | Question / Ambiguity | Proposed Decision | Status |
|---|---|---|---|---|
| Q-01 | Customer Registration | What information is required to register a customer? | Define a minimum set of required customer information, including basic contact details. The exact fields will be agreed upon before implementation. | Pending |
| Q-02 | Verification | Who approves a customer's verification upgrade? | Use an authorized verification approval process. The approval mechanism and responsible role must be confirmed by the team. | Pending |
| Q-03 | Daily Limits | Does the daily payment limit include service fees? | Count the total amount deducted from the wallet, including service fees, toward the daily limit. This proposal requires team confirmation. | Pending |
| Q-04 | Wallet Top-up | Are there minimum, maximum, or daily limits for wallet top-ups? | Treat top-up limits separately from bill payment limits until the team confirms the applicable rules. | Pending |
| Q-05 | Agent Cash | How does the system confirm that an agent has received the customer's cash? | Credit the customer's wallet only after the agent cash transaction has been explicitly confirmed. | Proposed |
| Q-06 | Refund | How can completed payments be refunded if Completed is a final payment state? | Consider managing completed-payment refunds through a separate refund record and approval process without changing the original payment state. Confirm this approach with the instructor. | Pending |
| Q-07 | Unknown Payments | What happens if a payment remains Unknown after all three retries? | Keep the funds held and wait for reconciliation. Do not issue an automatic refund while the payment outcome remains uncertain. | Defined by brief |
| Q-08 | Bill Inquiry | How long does a bill inquiry remain valid before payment? | Define an inquiry expiration period and require the system to validate the inquiry before processing payment. The exact validity period must be agreed upon. | Pending |

### 4.1 Decision Management

The proposed decisions will be reviewed by the project team before implementation.

Any unresolved business rule will be documented and, when necessary, clarified with the instructor to ensure consistency across requirements, diagrams, and implementation.



## 5. Requirements Prioritization

The functional requirements are prioritized according to their importance to the system's core functionality and business objectives.

The following table summarizes the priorities assigned to all 28 functional requirements in the project brief.

| Priority | Functional Requirements | Count |
|---|---|---:|
| Must | FR-1, FR-3, FR-4, FR-5, FR-6, FR-7, FR-8, FR-9, FR-10, FR-11, FR-12, FR-13, FR-14, FR-15, FR-16, FR-18, FR-20, FR-22, FR-25 | 19 |
| Should | FR-2, FR-17, FR-19, FR-21, FR-23, FR-24, FR-26 | 7 |
| Could | FR-27, FR-28 | 2 |
| **Total** | **FR-1 to FR-28** | **28** |

### 5.1 Priority Definitions

- **Must:** Essential requirements that must be implemented for the system to satisfy its core objectives.
- **Should:** Important requirements that improve system functionality but are not essential for its basic operation.
- **Could:** Optional features that may be implemented if time and resources permit.

All functional requirements retain the priorities specified in the original project brief.
