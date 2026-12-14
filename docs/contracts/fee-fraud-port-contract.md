# Fee and Fraud port contract (Payment Processing ↔ Nada)

This note is the hand-off between Mariam (Payment Processing) and Nada
(Catalog, Fees & Commissions, Fraud, Reconciliation). The interfaces and
their tests are the contract; the fakes are examples, not the final logic.

## 1. What to send Nada

Send the whole small pack, not only the fakes:

1. `payment/port/FeePort.java`
2. `payment/port/FeeBreakdown.java`
3. `payment/port/BillerKey.java`
4. `payment/port/FraudPort.java`
5. `payment/port/FraudCheckRequest.java`
6. `payment/port/FraudDecision.java`
7. `payment/port/FraudOutcome.java`
8. `test/.../port/fake/FakeFeePort.java`
9. `test/.../port/fake/FakeFraudPort.java`
10. `FakeFeePortTest.java` and `FakeFraudPortTest.java`
11. This note.

The fakes show the expected behaviour and are used by Mariam's tests. Nada
replaces them behind the same interfaces with the real Strategy and Chain
of Responsibility implementations. The patterns stay *inside* the fees and
fraud modules; they must not leak into the port signatures.

## 2. FeePort

```java
public interface FeePort {
    FeeBreakdown calculateFee(BillerKey biller, BigDecimal billAmount);
    BigDecimal commission(FeeBreakdown fee);
}
```

`FeeBreakdown(fee, total)` where `total = billAmount + fee`.

### When it is called

- `calculateFee` is called **once**, when the bill inquiry is created
  (FR-8). The fee and total are saved on the inquiry. The payment flow
  reuses those stored values and never recalculates them (Q-13).
- `commission` is called only after an **agent-assisted** payment reaches
  COMPLETED (FR-17). It is 40% of the service fee, not of the total.

### Rules (FR-16)

| Biller | Rule |
| --- | --- |
| ElectroCo (electricity) | fixed 2.50 EGP |
| AquaCo (water) | fixed 2.50 EGP |
| TopUpNet (mobile) | 1.5% of the amount, minimum 1.00 EGP |
| Internet | 2.00 EGP up to 200 EGP, 4.00 EGP above 200 EGP |
| Promotion window | fee = 0.00, commission = 0.00 |

### Non-negotiable details

- `BigDecimal` only, scale 2, `RoundingMode.HALF_UP`.
- Never return a negative fee or total.
- `commission` uses `fee.fee()`; using `fee.total()` is a bug.
- Invalid bill amount or unknown biller: throw `IllegalArgumentException`;
  the API maps it to 400.
- The module is stateless and safe to call from concurrent payments.

## 3. FraudPort

```java
public interface FraudPort {
    FraudDecision check(FraudCheckRequest request);
}
```

`FraudCheckRequest(customerId, agentId, biller, amount)`:

- `amount` is the **total the customer pays, including the service fee**
  (Q-03). It is not the bill amount.
- `agentId` is nullable and present only for agent-assisted payments.

`FraudDecision(outcome, reason)`:

- `allow()` for a payment that may continue.
- `reject(reason)` for a business rejection. `reason` is short and safe to
  show to the customer (payment column keeps 255 characters).
- A technical failure must **fail closed** (reject or raise a technical
  error); never allow a payment because the fraud module is down.
- Do not run the checks again when an idempotent request is replayed.

### Rule order (Chain of Responsibility)

1. Blocked account.
2. Single amount: 5.00 to 10,000.00 EGP.
3. Daily limit: 5,000 EGP Basic, 30,000 EGP Verified, including fees.
4. Velocity: more than 5 payments in 60 seconds -> block for 10 minutes.

The first rejection wins and returns its reason.

### Data the fraud module may need

- Blocked flag and verification level: call Hafsa's account interface, do
  not read her tables directly.
- Daily total and 60-second count: use `PaymentHistoryPort` below, do not
  read the `payment` table directly.
- Limits and thresholds come from configuration, not hardcoded values.

## 4. PaymentHistoryPort (provided by Mariam, used by Nada)

Proposed contract:

```java
public interface PaymentHistoryPort {
    PaymentActivity activitySince(UUID customerId, LocalDateTime since);
}

public record PaymentActivity(
        BigDecimal totalAmount,
        int paymentCount
) {
}
```

- Daily limit: `activitySince(customerId, startOfDay)`.
- Velocity: `activitySince(customerId, now.minusSeconds(60))`.
- Count only payments where money was actually reserved or used:
  `FUNDS_HELD`, `SENT_TO_BILLER`, `COMPLETED`, `UNKNOWN`, `FAILED`.
  Exclude `INITIATED`, `REJECTED` and `REFUNDED`.
- This keeps ownership clean: Nada never queries Mariam's tables.

## 5. Open points to agree before Nada codes

1. Time zone for "start of day" and the 60-second window (recommend one
   `Clock` and Africa/Cairo).
2. Whether a rejected fraud check is stored with a rule code as well as a
   reason (useful for support and the report).
3. Whether `commission` should take `BillerKey` too, for future
   biller-specific commission rules. Current contract is enough for MVP.
4. Confirm that a technical fraud failure fails closed.
