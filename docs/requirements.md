# PayLink – Phase 1 Requirements

## 1. Problem Summary

PayLink is a digital payment company that provides customers with a convenient way to pay utility bills, including electricity, water, mobile top-ups, and internet services, through their digital wallets.

The project aims to develop a backend system responsible for managing customer accounts, digital wallets, bill inquiries, payment processing, service fees, and agent commissions. The system integrates with external billers, each of which may use a different communication protocol and payment process.

The primary challenge is ensuring that all financial transactions are processed accurately, securely, and reliably. The system must prevent duplicate payments and negative wallet balances, handle biller failures and timeouts, and ensure that reserved funds are only charged or refunded when the payment outcome is known.

Additionally, PayLink must maintain accurate financial records through a ledger, support payment notifications, and reconcile its transactions against daily settlement files received from billers.

The system is designed using a modular and extensible approach, allowing new billers and services to be integrated without modifying the existing payment processing logic.

---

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

---

## 3. Functional Requirements — User Stories

This section translates the 28 functional requirements from the project brief into user stories with testable acceptance criteria using the Given/When/Then format.

### 3.1 US-01: Customer Registration

**Requirement:** FR-1  
**Priority:** Must

**User Story:**

As a customer, I want to register an account with my full name
and phone number, and provide an email address as an additional
contact channel, so that I can access PayLink services and
receive notifications on more than one channel.

**Acceptance Criteria:**

**AC-01: Successful Registration**

- **Given** a customer provides a valid full name and phone number
  (the primary account details) and a valid email address
  (the additional contact channel).
- **When** the customer submits the registration request.
- **Then** the system creates a new customer account with a
  Basic verification level and stores the provided contact details.

**AC-02: Invalid Registration Information**

- **Given** a customer provides missing or invalid required
  information, including an invalid email format.
- **When** the customer submits the registration request.
- **Then** the system rejects the registration and returns
  an appropriate validation error.

**AC-03: Alternative Contact Information**

- **Given** a customer has a registered email address.
- **When** a notification is generated.
- **Then** the email address is used as one of the notification
  channels (US-22), delivered independently of SMS, so an SMS
  failure does not prevent the email from being delivered.

### 3.2 US-02: Verification Upgrade

**Requirement:** FR-2  
**Priority:** Should

**User Story:**

As a customer, I want to upgrade my account to Verified
through an authorized approval process so that I can benefit
from a higher daily payment limit.

**Acceptance Criteria:**

**AC-01: Successful Verification Upgrade**

- **Given** a customer has a Basic verification level and
  an authorized Support Employee approves the upgrade.
- **When** the verification level is updated.
- **Then** the system changes the customer's verification
  level to Verified and applies the 30,000 EGP daily payment limit.
- **And** the system records the approval in the audit log.

**AC-02: Unapproved Verification Upgrade**

- **Given** a customer's verification upgrade has not been approved.
- **When** the system processes the verification status.
- **Then** the customer's verification level remains Basic
  and the daily payment limit remains 5,000 EGP.

**AC-03: Unauthorized Verification Approval**

- **Given** a user does not have the dedicated verification
  approval permission (`VERIFICATION_APPROVE`).
- **When** the user attempts to approve a verification upgrade.
- **Then** the system rejects the operation and records
  the unauthorized administrative action.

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

As a customer, I want to top up my wallet using a
simulated card payment or agent cash so that I can
add funds to my wallet and make future payments.

**Acceptance Criteria:**

**AC-01: Card Top-up**

- **Given** a customer submits a valid top-up request
  using a simulated card.
- **When** the simulated card payment is successful.
- **Then** the system credits the requested amount
  to the customer's available wallet balance and
  records the corresponding ledger and audit entries.

**AC-02: Agent Cash Top-up**

- **Given** a customer requests a wallet top-up through an agent.
- **When** the agent explicitly confirms receiving the cash.
- **Then** the system credits the requested amount
  to the customer's available wallet balance and
  records the corresponding ledger and audit entries.

**AC-03: Failed Top-up**

- **Given** a top-up transaction fails or is not confirmed.
- **When** the system processes the failed transaction.
- **Then** the wallet balance remains unchanged and
  no successful top-up ledger entry is created.

**AC-04: Separate Top-up Limits**

- **Given** a customer submits a wallet top-up request.
- **When** the system validates the requested amount.
- **Then** the system applies the configured wallet top-up
  limits separately from bill payment limits.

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

**AC-04: Financial Correction**

- **Given** an authorized financial correction is required
  for a previously recorded ledger entry.
- **When** the correction is approved and processed.
- **Then** the system creates a new ADJUSTMENT ledger entry
  linked to the original entry, without modifying or deleting
  the original ledger entry.
- **And** the system records the correction actor, reason,
  timestamp, and reference in the audit log.
- **And** the correction must not cause the available
  wallet balance to become negative.

**AC-05: Reject Invalid Financial Correction**

- **Given** a financial correction would cause the
  available wallet balance to become negative.
- **When** the system validates the correction.
- **Then** the system rejects the correction, leaves
  the ledger and wallet balances unchanged, and records
  the rejection reason in the audit log.

### 3.6 US-06: Biller and Service Management

**Requirement:** FR-6  
**Priority:** Must

**User Story:**

As an administrator, I want to add, edit, and disable billers and their services so that PayLink can change the services it offers without redeploying the system.

**Acceptance Criteria:**

**AC-01: Add a Biller and Service**

- **Given** an authenticated administrator provides valid biller details and at least one service with its required input fields and its minimum and maximum amounts.
- **When** the administrator submits the request.
- **Then** the system stores the biller and its services as active and writes an audit log entry recording who made the change and when.

**AC-02: Edit a Biller or Service**

- **Given** an existing biller or service.
- **When** the administrator changes its name, input fields, or minimum and maximum amounts.
- **Then** the new values apply to new inquiries and payments, previous payments keep their original data, and an audit log entry records the old and new values.

**AC-03: Disable a Biller**

- **Given** an active biller.
- **When** the administrator disables it.
- **Then** the biller no longer appears in the customer biller list, new inquiries and payments for it are rejected with a "biller unavailable" reason, and payments already in progress continue normally.

**AC-04: Unauthorized Access**

- **Given** a user who does not have the administrator role.
- **When** the user tries to add, edit, or disable a biller or service.
- **Then** the system rejects the request and nothing is changed.

**AC-05: Invalid Biller Data**

- **Given** an administrator submits invalid data, such as a minimum amount greater than the maximum amount or a missing biller code.
- **When** the request is processed.
- **Then** the system rejects it and returns a validation error.

### 3.7 US-07: View Billers and Required Input Fields

**Requirement:** FR-7  
**Priority:** Must

**User Story:**

As a customer, I want to see the list of available billers and the information each one requires so that I know what to enter before paying a bill.

**Acceptance Criteria:**

**AC-01: List Active Billers**

- **Given** several billers exist and some of them are active.
- **When** an authenticated customer requests the biller list.
- **Then** the system returns only the active billers and their active services.

**AC-02: Show Required Input Fields**

- **Given** a customer selects a service.
- **When** the customer requests the service details.
- **Then** the system returns the input fields the service requires (for example, a meter number for electricity or a phone number for mobile top-up) with their types, and the minimum and maximum payment amounts.

**AC-03: Hide Disabled Billers**

- **Given** a biller or service has been disabled.
- **When** a customer requests the biller list.
- **Then** the disabled biller or service is not included.

### 3.8 US-08: Bill Inquiry with Fee and Total

**Requirement:** FR-8  
**Priority:** Must

**User Story:**

As a customer, I want to inquire about my bill and see the amount, the fee, and the total before paying so that I know exactly what will be deducted from my wallet.

**Acceptance Criteria:**

**AC-01: Successful Inquiry**

- **Given** an authenticated customer selects an active service and enters valid required fields, and the biller reports a bill of 350.00 EGP.
- **When** the customer requests a bill inquiry.
- **Then** the system returns the bill amount of 350.00 EGP, the service fee of 2.50 EGP calculated from the configured fee rules, the total of 352.50 EGP, and the time the inquiry expires, without moving any money.

**AC-02: Invalid Input Fields**

- **Given** a customer omits a required field or enters a value in an invalid format.
- **When** the customer requests a bill inquiry.
- **Then** the system returns a validation error and does not call the biller.

**AC-03: Biller Error or Timeout**

- **Given** the biller returns an error or does not answer within the timeout.
- **When** the customer requests a bill inquiry.
- **Then** the system returns a clear error message, creates no usable inquiry, and leaves the wallet unchanged.

**AC-04: No Bill Due**

- **Given** the biller reports that no bill is due for the entered details.
- **When** the customer requests a bill inquiry.
- **Then** the system tells the customer that no bill is due and does not allow a payment for it.

**AC-05: Inquiry Is Saved with Its Fee**

- **Given** a successful inquiry has been returned to the customer.
- **When** the inquiry is stored.
- **Then** the system saves the bill amount, fee, total, and expiry time, so that the amounts shown to the customer are the amounts used if the customer pays before the expiry.

### 3.9 US-09: Pay a Bill from the Wallet

**Requirement:** FR-9  
**Priority:** Must

**User Story:**

As a customer, I want to pay a bill from my wallet so that I do not have to visit the biller's office.

**Acceptance Criteria:**

**AC-01: Successful Payment**

- **Given** an authenticated customer has a valid, unexpired inquiry with a total of 352.50 EGP, an available balance of at least 352.50 EGP, and passes the fraud checks.
- **When** the customer submits the payment with an idempotency key.
- **Then** the system holds 352.50 EGP, sends the payment to the biller, and when the biller confirms, the payment becomes Completed and the customer receives the payment reference and the final result.

**AC-02: Insufficient Funds**

- **Given** the customer's available balance is lower than the payment total.
- **When** the customer submits the payment.
- **Then** the payment becomes Rejected with an "insufficient funds" reason, no hold is created, and the biller is not called.

**AC-03: Missing or Expired Inquiry**

- **Given** the customer submits a payment with no inquiry, or with an expired inquiry.
- **When** the system validates the request.
- **Then** the system rejects the payment, asks the customer to run a new inquiry, and creates no hold.

**AC-04: Payment Amount Must Match the Inquiry**

- **Given** a valid inquiry exists.
- **When** the customer submits a payment with an amount different from the inquiry total.
- **Then** the system rejects the payment with a validation error.

**AC-05: Disabled Biller**

- **Given** the biller was disabled after the inquiry was made.
- **When** the customer submits the payment.
- **Then** the system rejects the payment with a "biller unavailable" reason and creates no hold.

### 3.10 US-10: Idempotent Payment Requests

**Requirement:** FR-10  
**Priority:** Must

**User Story:**

As a customer, I want a repeated payment request not to charge me twice so that a slow or unstable network does not cost me money.

**Acceptance Criteria:**

**AC-01: Duplicate Request Returns the Original Result**

- **Given** a payment was submitted with idempotency key K1.
- **When** the same request with key K1 arrives again, whether the first payment is finished or still in progress.
- **Then** the system returns the original payment reference and status, and creates no second payment, hold, ledger entry, or biller request.

**AC-02: Different Keys Are Independent**

- **Given** two payment requests with different idempotency keys.
- **When** both are processed.
- **Then** each is handled as a separate payment, subject to its own balance and fraud checks.

**AC-03: Same Key with Different Content**

- **Given** key K1 was already used for a payment.
- **When** a new request uses K1 but with different details, such as another amount or another service.
- **Then** the system rejects the new request with a conflict error and leaves the original payment unchanged.

**AC-04: Simultaneous Duplicate Requests**

- **Given** two identical requests with the same key arrive at the same moment.
- **When** the system processes them.
- **Then** exactly one payment is created and both requests receive the same result.

**AC-05: Missing Idempotency Key**

- **Given** a payment request without an idempotency key.
- **When** the system validates the request.
- **Then** the system rejects it with a validation error.

### 3.11 US-11: Payment Life Cycle

**Requirement:** FR-11  
**Priority:** Must

**User Story:**

As a PayLink operator, I want every payment to follow the defined life cycle and no other transitions so that the payment status is always reliable and auditable.

**Acceptance Criteria:**

**AC-01: Allowed Transitions**

- **Given** a payment is in one of the life cycle states.
- **When** one of the defined events occurs.
- **Then** the payment moves only to the state defined for that event: Initiated to FundsHeld or Rejected; FundsHeld to SentToBiller; SentToBiller to Completed, Failed, or Unknown; Unknown to Completed or Failed; Failed to Refunded.

**AC-02: Illegal Transition Rejected**

- **Given** a payment is in a state that does not allow the event, for example a Completed payment that receives a "failed" message from the biller.
- **When** the system processes the event.
- **Then** the system refuses the transition, keeps the current state, and logs the attempt.

**AC-03: Final States**

- **Given** a payment is in Completed, Rejected, or Refunded.
- **When** any further event arrives.
- **Then** the payment state does not change.

**AC-04: Transition History**

- **Given** a payment changes state.
- **When** the transition is saved.
- **Then** the system records the previous state, the new state, the time, and the reason.

**AC-05: Unknown Is Never Refunded Automatically**

- **Given** a payment is in the Unknown state.
- **When** the system has not yet received a confirmation that the biller did not receive the payment.
- **Then** the system does not release the hold and does not refund the customer.

### 3.12 US-12: Fund Holds

**Requirement:** FR-12  
**Priority:** Must

**User Story:**

As a customer, I want my money to be reserved before the biller is called and returned if the payment fails so that I never lose money for a payment that did not happen.

**Acceptance Criteria:**

**AC-01: Hold Before Calling the Biller**

- **Given** a payment passed the fraud checks and the wallet has enough funds.
- **When** the system accepts the payment.
- **Then** the total amount moves from the available balance to the held balance through ledger entries, the payment becomes FundsHeld, and only after that the request is sent to the biller.

**AC-02: Hold Becomes a Charge on Success**

- **Given** a payment is in SentToBiller and the biller confirms it.
- **When** the payment becomes Completed.
- **Then** the held amount becomes a final charge and the held balance decreases by the payment total.

**AC-03: Hold Released on Failure**

- **Given** a payment is in the Failed state.
- **When** the system releases the hold.
- **Then** the held amount returns to the available balance through a ledger entry, the payment becomes Refunded, and the customer's available balance equals its value before the payment.

**AC-04: Hold Stays While Unknown**

- **Given** a payment is in the Unknown state.
- **When** the biller outcome is still not known.
- **Then** the held amount stays held and is not available for other payments.

**AC-05: Concurrent Payments**

- **Given** a wallet balance covers only one of two payments that arrive at the same moment.
- **When** both are processed.
- **Then** one payment is held and continues, the other becomes Rejected, and the available balance never becomes negative.

### 3.13 US-13: Payment Timeout and Retry Handling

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

### 3.14 US-14: Asynchronous Payment Callbacks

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

### 3.15 US-15: Multiple Biller Integrations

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

### 3.16 US-16: Service Fees and Promotions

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

### 3.17 US-17: Agent Payments and Commission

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

### 3.18 US-18: Payment Limits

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

### 3.19 US-19: Payment Velocity Checks and Account Blocking

**Requirement:** FR-19  
**Priority:** Should

**User Story:**

As a PayLink system, I want to monitor the number of payments made by each account within a specific time period so that accounts exceeding the allowed payment frequency are temporarily blocked.

**Acceptance Criteria:**

**AC-01: Exceed Payment Frequency Limit**

- **Given** an account makes more than 5 payments within 60 seconds.
- **When** the system detects that the payment frequency limit has been exceeded.
- **Then** the system blocks the account for 10 minutes.

### 3.20 US-20: Support Payment Search and History

**Requirement:** FR-20  
**Priority:** Must

**User Story:**

As a support employee, I want to search for a payment using its unique reference so that I can review its complete history and investigate payment issues.

**Acceptance Criteria:**

**AC-01: Search Payment by Reference**

- **Given** a support employee provides a payment reference.
- **When** the employee searches for the payment.
- **Then** the system retrieves the matching payment and displays its full history.

### 3.21 US-21: Support Account Blocking and Unblocking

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

**AC-03: Unauthorized Block or Unblock**

- **Given** a user does not have the `ACCOUNT_BLOCK` permission.
- **When** the user attempts to block or unblock an account.
- **Then** the system rejects the operation, leaves the account
  unchanged, and records the rejected attempt in the audit log.

**AC-04: Reason Required**

- **Given** a support employee blocks or unblocks an account.
- **When** the request has no reason.
- **Then** the system rejects the request with a validation error.

### 3.22 US-22: Payment Completion and Failure Notifications

**Requirement:** FR-22  
**Priority:** Must

**User Story:**

As a customer, I want to receive notifications through
SMS, email, and push channels when my payment is completed
or fails so that I am informed of the transaction outcome.

**Acceptance Criteria:**

**AC-01: Notification on Payment Completion**

- **Given** a customer's payment transitions to the Completed state.
- **When** the payment outcome is finalized.
- **Then** the system sends notifications through SMS, email,
  and push channels containing the payment reference
  and completion details.

**AC-02: Notification on Payment Failure**

- **Given** a customer's payment fails with a confirmed outcome.
- **When** the failure is recorded and the associated hold
  is successfully released.
- **Then** the system sends notifications through SMS,
  email, and push channels informing the customer of
  the failure reason and that the held funds have been released.

**AC-03: Independent Notification Channels**

- **Given** a notification must be delivered through multiple channels.
- **When** one notification provider becomes unavailable.
- **Then** the system continues attempting delivery through
  the other channels independently, without changing
  the payment outcome.

### 3.23 US-23: Notification Retry Mechanism

**Requirement:** FR-23  
**Priority:** Should

**User Story:**

As a system operator, I want failed notifications to be automatically retried up to three times before being marked as undelivered so that temporary provider issues do not cause missed customer alerts.

**Acceptance Criteria:**

**AC-01: Successful Retry Within Limit**

- **Given** a notification fails to deliver on the initial attempt.
- **When** the system retries sending the notification within the 3-attempt limit and the provider responds successfully.
- **Then** the system marks the notification status as Delivered and stops further retries.

**AC-02: Exhausting Maximum Retries**

- **Given** a notification fails on the initial attempt and all 3 subsequent retry attempts.
- **When** the third retry fails.
- **Then** the system marks the notification status as Undelivered and stops further automatic retry attempts.

**AC-03: Independent Channel Retry Handling**

- **Given** a notification delivery attempt fails on one channel.
- **When** the system performs automatic retries.
- **Then** retry attempts and delivery status are tracked
  independently for each notification channel.
- **And** exhausting retries on one channel does not stop
  delivery attempts on the other channels.
- **And** notification delivery failures do not reverse
  or modify the original payment outcome.

### 3.24 US-24: Dynamic Fee and Limit Configuration

**Requirement:** FR-24  
**Priority:** Should

**User Story:**

As an administrator, I want to edit service fee and payment limit values dynamically so that business rules can be updated without redeploying the backend application.

**Acceptance Criteria:**

**AC-01: Update Fee or Limit Without Redeployment**

- **Given** an authenticated administrator accesses the system configuration settings.
- **When** the administrator updates a valid service fee or daily payment limit value and saves the change.
- **Then** the system persists the new value and applies it immediately to subsequent transactions without requiring an application restart or redeployment.

**AC-02: Invalid Configuration Value**

- **Given** an administrator attempts to set a negative or invalid fee or limit value.
- **When** the administrator submits the update.
- **Then** the system rejects the change, retains the previous valid configuration, and returns a validation error.

### 3.25 US-25: Comprehensive Audit Logging

**Requirement:** FR-25  
**Priority:** Must

**User Story:**

As a compliance auditor or finance team member, I want every money movement and administrative action to be recorded in an immutable audit log so that all critical operations are traceable and accountable.

**Acceptance Criteria:**

**AC-01: Log Money Movements**

- **Given** any financial operation occurs (such as a top-up, fund hold, payment completion, commission payout, or refund).
- **When** the operation is processed.
- **Then** the system writes an audit log entry capturing the actor, timestamp, transaction reference, amount, and action details.

**AC-02: Log Administrative Actions**

- **Given** an administrator performs a configuration or management action (such as modifying fees, limits, or biller statuses).
- **When** the action is executed.
- **Then** the system records an audit log entry with the administrator's identity, timestamp, and before/after values.

**AC-03: Audit Every Ledger Entry**

- **Given** a new ledger entry is created.
- **When** the financial operation is recorded.
- **Then** the system creates a corresponding audit log entry
  containing the ledger entry reference, actor, timestamp,
  amount, and action details.

**AC-04: Atomic Financial and Audit Recording**

- **Given** a financial operation creates a ledger entry
  and a corresponding audit record.
- **When** the operation is committed to the database.
- **Then** the ledger entry and audit record are persisted
  within the same database transaction.
- **And** if either operation fails, the entire transaction
  is rolled back.

**AC-05: Preserve Audit History**

- **Given** an audit log entry has been recorded.
- **When** the system processes subsequent operations.
- **Then** previously recorded audit entries cannot be
  modified or deleted through normal application operations.

### 3.26 US-26: Daily Reconciliation Report Generation

**Requirement:** FR-26  
**Priority:** Should

**User Story:**

As a finance team member, I want the system to generate a daily reconciliation report from a biller's settlement file so that I can verify internal payment records against biller settlements and identify discrepancies.

**Acceptance Criteria:**

**AC-01: Generate Reconciliation Report with Matches and Discrepancies**

- **Given** a valid daily settlement file is uploaded or received from a biller.
- **When** the system runs the daily reconciliation process.
- **Then** the system compares settlement records against internal payment records and produces a report summarizing matched transactions, missing records, and amount mismatches.

**AC-02: Invalid Settlement File Format**

- **Given** a malformed or unreadable settlement file is provided.
- **When** the reconciliation process is triggered.
- **Then** the system aborts the reconciliation for that file and logs a descriptive file parsing error.
- **And** the system stores no partial report or reconciliation items for the invalid file.

**AC-03: Failed Payment Appears in Settlement**

- **Given** a valid settlement record contains the PayLink payment reference and bill amount for a PayLink payment in the `FAILED` state.
- **When** the reconciliation process runs.
- **Then** the report records the item as a discrepancy requiring manual review.
- **And** the payment state, wallet balances, and ledger entries remain unchanged.

### 3.27 US-27: Completed Payment Refund Request and Approval

**Requirement:** FR-27  
**Priority:** Could

**User Story:**

As a customer, I want to request a refund for a completed payment so that a support employee can review and approve returning the funds to my wallet when eligible.

**Acceptance Criteria:**

**AC-01: Submit Refund Request**

- **Given** a customer has a payment in the Completed state with no active refund request.
- **When** the customer submits a refund request with a valid reason.
- **Then** the system creates a pending refund record linked to the original payment without altering the original Completed payment state.

**AC-02: Support Employee Approves Refund**

- **Given** a pending refund request exists.
- **When** an authorized support employee approves the refund request.
- **Then** the system credits the refunded amount back to the customer's available wallet balance, records the corresponding ledger and audit entries, and marks the refund request as Approved.

**AC-03: Support Employee Rejects Refund**

- **Given** a pending refund request exists.
- **When** an authorized support employee rejects the refund request.
- **Then** the system marks the refund request as Rejected and leaves the customer's wallet balance unchanged.

### 3.28 US-28: Daily Operational Totals Dashboard

**Requirement:** FR-28  
**Priority:** Could

**User Story:**

As an administrator, I want to view daily operational totals—including total payments, service fees earned, agent commissions paid, and failures per biller—so that I can monitor daily system performance and financial metrics.

**Acceptance Criteria:**

**AC-01: View Daily Totals Summary**

- **Given** transactions have been processed on a selected date.
- **When** an authenticated administrator requests the daily totals report.
- **Then** the system displays the total completed payment volume, total service fees earned, total agent commissions paid, and the failure count broken down per biller for that day.

**AC-02: Date With No Transactions**

- **Given** no transactions occurred on a selected date.
- **When** an authenticated administrator requests the daily totals report.
- **Then** the system displays zero values for all totals and an empty failure breakdown without errors.

---

## 4. Questions, Ambiguities, and Decisions

During the requirements analysis, several details were identified as unclear or insufficiently specified in the project brief. The following questions and proposed decisions are documented to establish a consistent understanding of the system.

| ID | Area | Question / Ambiguity | Proposed Decision | Status |
|---|---|---|---|---|
| Q-01 | Customer Registration | What information is required to register a customer? | Full name and phone number are the primary account details. An email address is also required at registration and is used as an additional contact channel (one of the independent notification channels, US-22), not as a replacement for the phone. Email format validation is required; email ownership verification is a separate concern. | Approved (Hafsa) |
| Q-02 | Verification | Who approves a customer's verification upgrade? | An authorized Support Employee with dedicated verification approval permission approves or rejects the upgrade. Every approval decision is recorded in the audit log. Permission codes: `VERIFICATION_APPROVE` (verification upgrade) and `ACCOUNT_BLOCK` (block and unblock). | Approved (Hafsa) |
| Q-03 | Daily Limits | Does the daily payment limit include service fees? | Count the total amount deducted from the wallet, including service fees, toward the daily limit. This proposal requires team confirmation. | Pending |
| Q-04 | Wallet Top-up | Are there minimum, maximum, or daily limits for wallet top-ups? | Treat top-up limits separately from bill payment limits. Top-up limits are configurable; their numerical values remain to be agreed upon. | Approved (Hafsa - policy). Implemented defaults: minimum 10.00 EGP and maximum 10,000.00 EGP, configurable (`paylink.topup.min-amount`, `paylink.topup.max-amount`); values pending team confirmation. |
| Q-05 | Agent Cash | How does the system confirm that an agent has received the customer's cash? | Credit the customer's wallet only after the agent explicitly confirms receiving the cash. Failed or unconfirmed top-ups must not change the wallet balance. | Approved (Hafsa) |
| Q-06 | Refund | How can completed payments be refunded if Completed is a final payment state? | Consider managing completed-payment refunds through a separate refund record and approval process without changing the original payment state. Confirm this approach with the instructor. | Pending |
| Q-07 | Unknown Payments | What happens if a payment remains Unknown after all three retries? | Keep the funds held and wait for reconciliation. Do not issue an automatic refund while the payment outcome remains uncertain. | Defined by brief |
| Q-08 | Bill Inquiry | How long does a bill inquiry remain valid before payment? | An inquiry is valid for **5 minutes** from creation. The value lives in configuration (`paylink.payment.inquiry-validity=5m`) so it can be changed without editing code. The payment flow checks the expiry before any hold; an expired or missing inquiry is rejected and no hold is created. The team assumption is now implemented as `BillInquiry.expiresAt`. | Approved (team) - implemented |
| Q-09 | Idempotency | What is the scope of an idempotency key and how long is it kept? | A key is unique per customer. Keys are kept for **24 hours** (`paylink.payment.idempotency-retention=24h`) and the expiry is derived from `payment.created_at + retention` (no extra column). Within the window a repeat of the same request returns the original payment; the same key with different request details is rejected with HTTP 409. After 24 hours the key is expired and is rejected with HTTP 409 (`IdempotencyExpiredException`); the original payment is unchanged. An expired key is not reused for a new payment, so the customer starts a new inquiry with a new key. | Approved (team) - implemented |
| Q-10 | Idempotency | What happens when the same key arrives with different request details? | Reject with a conflict error and keep the original payment unchanged. | Proposed |
| Q-11 | Biller Management | What happens to payments in progress when a biller is disabled? | They continue to completion. Only new inquiries and payments are blocked. | Proposed |
| Q-12 | Bill Inquiry | NetCo has no live inquiry. How does FR-8 apply to it? | FR-8 applies to the live billers (ElectroCo, AquaCo, TopUpNet). NetCo is optional in the brief and is handled in the batch design if implemented. | Pending |
| Q-13 | Bill Inquiry | If fee rules change between the inquiry and the payment, which fee applies? | The fee saved with the inquiry applies until the inquiry expires (5 minutes, Q-08). Fee rules are read when the inquiry is created, and the saved `service_fee` and `total_amount` are the amounts the payment uses; changing a fee setting later does not change an existing inquiry (FR-8 AC-05). | Approved (team) - implemented |
| Q-14 | Payment | Can a customer pay part of a bill? | No. The payment must equal the inquiry total. AquaCo also rejects payments above the bill amount. | Proposed |
| Q-15 | Wallet / Hold | The balance is the sum of ledger entries, so how is the held balance represented? | Each ledger entry has a bucket (AVAILABLE or HELD). A hold is a pair of entries: minus from AVAILABLE and plus to HELD. Both balances are sums over the ledger. Ledger entries are immutable and financial operations are recorded transactionally. | Approved (Hafsa) |
| Q-16 | Life Cycle | The brief says Refunded is final and Failed leads to Refunded, while Q-06 discusses refunding Completed payments. | Failed to Refunded means the hold was released (a state change). A refund of a Completed payment (FR-27, Could) uses a separate refund record and does not change the original payment state. Clarifies Q-06. | Proposed |
| Q-17 | Ledger Corrections | How should incorrectly recorded financial movements be corrected? | Introduce an ADJUSTMENT ledger entry linked to the original ledger entry. Corrections require authorization and a documented reason, and must not modify or delete existing ledger entries or cause a negative available wallet balance. The correction and its audit record must be saved transactionally. A rejected correction is recorded in the audit log (action `WALLET_ADJUSTMENT_REJECTED`) with the actor and the reason, even though the correction itself is rolled back. | Approved (Hafsa) |
| Q-18 | Security | Phase 2 has no login. How are staff and agent actions identified? | Authentication is out of scope for Phase 2. Staff and agent ids are sent in the request and checked against the database permissions; they must come from an authenticated token when authentication is added. | Proposed |

### 4.1 Decision Management

Decisions are reviewed and approved by the team members
responsible for the corresponding modules.

Approved decisions within the Accounts & Wallet,
Ledger, Top-up, Audit Log, and Notifications scope
are maintained by Hafsa.

Decisions that affect multiple modules must be coordinated
with the owners of the related modules before final approval.

Decisions owned by other team members remain under
their respective owners' responsibility.

Any unresolved business rule will be documented and,
when necessary, clarified with the instructor to ensure
consistency across requirements, diagrams, and implementation.

Approved decisions must be reflected consistently in the
requirements, domain diagrams, database schema, and implementation.

---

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

---

## 6. Non-Functional Requirements

The following six non-functional requirements are measurable. Each requirement includes a method for demonstrating its result through tests or reports.

| ID | Quality | Measurable Requirement | Evidence (How It Is Proven) |
|---|---|---|---|
| NFR-01 | Correctness | 0 double charges and 0 negative wallet balances in the duplicate and concurrency tests. | Automated tests for hard case 1 (duplicate request) and hard case 4 (simultaneous payments, balance covers only one), plus a database check that returns 0 wallets with a negative available balance. Shown in the CI test report. |
| NFR-02 | Performance | The system sustains 100 payments per second for 60 seconds against the mock billers, with fewer than 1% server errors (the error limit is a team assumption). | Load test run against the mock billers. The result (throughput and error rate) is stored in the Phase 2 report. |
| NFR-03 | Resilience | During a 60-second outage of one biller, 0 payments to the other billers fail because of that outage. A payment to the failing biller becomes Unknown after the 10-second timeout and its money stays held. | Integration test with a mock biller configured to fail or be slow (hard cases 2 and 3), run while payments to the other billers continue. |
| NFR-04 | Modifiability | Adding a new biller changes 0 files outside the Biller Integration module and configuration. | Hard case 8: the pull request that adds a mock biller, with its `git diff --stat` shown in the report. A review of the ElectroCo v2 change request. |
| NFR-05 | Auditability | 100% of money movements and admin actions have an audit record with who, when, and why. | A SQL query that returns 0 ledger entries without an audit record, and an automated test that checks this after each payment scenario. Test `WalletAdjustmentAuditIntegrationTest.everyKindOfLedgerEntry_shouldHaveAnAuditRecord` creates every kind of ledger entry (hold, release, capture, top-up, commission, refund, adjustment) and checks with SQL that 0 entries have no audit record. |
| NFR-06 | Testability | At least 70% line coverage on the domain logic, measured in CI. | A coverage report (JaCoCo for Spring Boot) produced by the GitHub Actions pipeline on every push. Enforced in CI: `mvn verify` fails below 70% line coverage (JaCoCo `check`) and the report is uploaded as a build artifact. |