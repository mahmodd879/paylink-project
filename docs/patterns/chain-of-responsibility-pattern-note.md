# Pattern Note: Chain of Responsibility (Fraud Checks)

**Owner:** Nada | **Module:** `com.paylink.paylink.fraud`

## 1. The problem
Before any money is held, a payment must pass four checks in a fixed order:
blocked account, single amount (5 to 10,000 EGP), daily limit
(5,000 basic / 30,000 verified, fee included) and velocity (more than 5
payments in 60 seconds blocks the account for 10 minutes).
Putting all of them in one method makes it long, hard to test, and every new
rule means editing code that already works.

## 2. Code before
    if (accounts.isBlocked(id)) return reject("Account is blocked");
    if (amount < 5 || amount > 10000) return reject("Amount out of range");
    if (spentToday + amount > limit) return reject("Daily limit exceeded");
    if (countLastMinute > 5) { block(id); return reject("Too many payments"); }
    return allow();
Problems: one big method, hardcoded numbers, rules cannot be tested alone,
and the order is buried in the code.

## 3. AI prompt
You are a senior Java engineer. I have four fraud checks that run before a bill
payment: blocked account, single amount between 5 and 10,000 EGP, daily limit
(5,000 basic / 30,000 verified, fee included) and velocity (more than 5 payments
in 60 seconds blocks the account for 10 minutes). Refactor them into a Chain of
Responsibility. Constraints: each rule is its own class, the first rejection
stops the chain, a rejection is returned (not thrown), a rule failure must fail
closed, all limits are passed in from outside (no hardcoded numbers), BigDecimal
only, TDD (failing test first). Output: the rule interface, the four rules and
the class that runs the chain.`

## 4. My critique of the AI answer
- My first design used my own `PaymentContext` and `FraudResult` types.
  Mariam's `FraudPort` already defines `FraudCheckRequest` and `FraudDecision`,
  so I dropped mine and used hers.
- I first assumed the current payment was not yet saved when the fraud check
  runs. Reading `PaymentServiceImpl` showed it is saved first (state INITIATED),
  so `countSince` includes it (the sixth payment is rejected with `count > 5`)
  and `sumToday` excludes it (the rule adds `request.amount()` itself).
- I proposed an `activitySince` port shape that did not exist on `main`.
  I checked `origin/main`, found `sumToday`/`countSince`, and reverted.
- Rule failures must fail closed (Mariam's contract), so `FraudService`
  returns a rejection if any rule throws.

## 5. Final code
- `FraudRule` (interface): `FraudDecision check(FraudCheckRequest)`
- `BlockedAccountRule`, `SingleAmountRule`, `DailyLimitRule`, `VelocityRule`
- `FraudService implements FraudPort`: runs the rules in order, stops at the
  first rejection, returns a rejection on any exception.
- `FraudConfiguration`: builds the chain and reads limits from `ConfigService`.
- `PaymentHistoryAdapter`: implements `PaymentHistoryPort` on the payment table.

## 6. Why it fits
Each rule is small and tested alone. Adding a rule means a new class and one
line in the list, with no change to the other rules or to the payment flow.

## 7. Evidence (TDD)
b2a7260 (HEAD -> feature/fees-fraud-wiring, origin/feature/fees-fraud-wiring) fix: fall back to default settings so the context starts without seeded data
8c2eabe feat: wire fraud rules into FraudPort bean
734ad93 feat: implement FraudService as a chain of rules
ab0b114 feat: implement VelocityRule
3d8af60 feat: implement DailyLimitRule
38cd40f feat: implement BlockedAccountRule
707ab02 refactor: validate SingleAmountRule bounds and extract rejectAmount
170d332 feat: implement FraudRule and SingleAmountRule