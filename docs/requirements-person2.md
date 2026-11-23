# Requirements: Person 2 Contribution (Architecture)

> This file is merged into `docs/requirements.md` by the Requirements lead.
> Section numbers continue the numbering used in `requirements.md`:
> stories go after 3.5, the NFRs become a new section, and the questions are appended to section 4.

---

## 3. Functional Requirements: User Stories (continued)

This part translates FR-6 to FR-12 (biller management, catalog, bill inquiry, payment, idempotency, life cycle, and holds) into user stories with testable acceptance criteria in Given/When/Then format.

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

---

## 4. Questions, Ambiguities, and Decisions (additions)

These rows are appended to the table in section 4 of `requirements.md`.

| ID | Area | Question / Ambiguity | Proposed Decision | Status |
|---|---|---|---|---|
| Q-09 | Idempotency | What is the scope of an idempotency key and how long is it kept? | A key is unique per customer. Keys are kept for 24 hours (team assumption; the brief gives no value). | Pending |
| Q-10 | Idempotency | What happens when the same key arrives with different request details? | Reject with a conflict error and keep the original payment unchanged. | Proposed |
| Q-11 | Biller Management | What happens to payments in progress when a biller is disabled? | They continue to completion. Only new inquiries and payments are blocked. | Proposed |
| Q-12 | Bill Inquiry | NetCo has no live inquiry. How does FR-8 apply to it? | FR-8 applies to the live billers (ElectroCo, AquaCo, TopUpNet). NetCo is optional in the brief and is handled in the batch design if implemented. | Pending |
| Q-13 | Bill Inquiry | If fee rules change between the inquiry and the payment, which fee applies? | The fee saved with the inquiry applies until the inquiry expires. Refines Q-08: proposed validity of 5 minutes (team assumption). | Proposed |
| Q-14 | Payment | Can a customer pay part of a bill? | No. The payment must equal the inquiry total. AquaCo also rejects payments above the bill amount. | Proposed |
| Q-15 | Wallet / Hold | The balance is the sum of ledger entries, so how is the held balance represented? | Each ledger entry has a bucket (AVAILABLE or HELD). A hold is a pair of entries: minus from AVAILABLE and plus to HELD. Both balances are sums over the ledger. | Proposed |
| Q-16 | Life Cycle | The brief says Refunded is final and Failed leads to Refunded, while Q-06 discusses refunding Completed payments. | Failed to Refunded means the hold was released (a state change). A refund of a Completed payment (FR-27, Could) uses a separate refund record and does not change the original payment state. Clarifies Q-06. | Proposed |

---

## 6. Non-Functional Requirements

Six measurable non-functional requirements. Each one has a number and a way to prove it in a test or a report (the brief requires that "your tests or reports must show the number").

| ID | Quality | Measurable Requirement | Evidence (how it is proven) |
|---|---|---|---|
| NFR-01 | Correctness | 0 double charges and 0 negative wallet balances in the duplicate and concurrency tests. | Automated tests for hard case 1 (duplicate request) and hard case 4 (simultaneous payments, balance covers only one), plus a database check that returns 0 wallets with a negative available balance. Shown in the CI test report. |
| NFR-02 | Performance | The system sustains 100 payments per second for 60 seconds against the mock billers, with fewer than 1% server errors (the error limit is a team assumption). | Load test run against the mock billers. The result (throughput and error rate) is stored in the Phase 2 report. |
| NFR-03 | Resilience | During a 60-second outage of one biller, 0 payments to the other billers fail because of that outage. A payment to the failing biller becomes Unknown after the 10-second timeout and its money stays held. | Integration test with a mock biller configured to fail or be slow (hard cases 2 and 3), run while payments to the other billers continue. |
| NFR-04 | Modifiability | Adding a new biller changes 0 files outside the Biller Integration module and configuration. | Hard case 8: the pull request that adds a mock biller, with its `git diff --stat` shown in the report. A review of the ElectroCo v2 change request. |
| NFR-05 | Auditability | 100% of money movements and admin actions have an audit record with who, when, and why. | A SQL query that returns 0 ledger entries without an audit record, and an automated test that checks this after each payment scenario. |
| NFR-06 | Testability | At least 70% line coverage on the domain logic, measured in CI. | A coverage report (JaCoCo for Spring Boot) produced by the GitHub Actions pipeline on every push. |
