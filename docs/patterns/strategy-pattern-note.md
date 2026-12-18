# Pattern Note: Strategy (Fees)

**Owner:** Nada | **Module:** `com.paylink.paylink.fees`

## 1. The problem
Each biller type charges a different fee: electricity and water a fixed
2.50 EGP, mobile top-up 1.5% (minimum 1 EGP), internet tiered
(2 EGP up to 200, 4 EGP above), and a promotion can make any of them free.
Without a pattern the payment code would need an `if/else` on the biller name,
and every new biller or fee rule would force a change in code that is already tested.

## 2. Code before
    BigDecimal fee;
    if (biller.equals("ELECTRO") || biller.equals("AQUA")) {
        fee = new BigDecimal("2.50");
    } else if (biller.equals("TOPUPNET")) {
        fee = amount.multiply(new BigDecimal("0.015")).max(BigDecimal.ONE);
    } else if (biller.equals("NETCO")) {
        fee = amount.compareTo(new BigDecimal("200")) <= 0 ? TWO : FOUR;
    }
Problems: hardcoded numbers (breaks the "numbers in config" rule),
one growing method, every change risks the other branches.

## 3. AI prompt
You are a senior Java engineer. I have a fee calculation that differs by biller:
fixed 2.50 for electricity and water, 1.5% with a minimum of 1 EGP for mobile,
and tiered (2 up to 200, 4 above) for internet. Refactor it using the Strategy
pattern. Constraints: BigDecimal only, scale 2 with HALF_UP, no hardcoded
numbers, TDD (failing test first). Output: the interface and one class per rule.

## 4. My critique of the AI answer
(Write what was wrong, unnecessary or risky. Real examples from our work:)
- My first `FeePort` suggestion (`calculate(String, BigDecimal)` returning
  `FeeQuote`) did not match Mariam's contract (`calculateFee(BillerKey, ...)`
  returning `FeeBreakdown`). We followed her port, because the payment module owns it.
- `FeeService` first selected the strategy by the full `BillerKey`;
  Mariam's simulated port selects by `billerCode` only, so we changed it.
- Rounding and validation were missing in the first version and were added in refactor commits.

## 5. Final code
- `FeeStrategy` (interface): `BigDecimal calculate(BigDecimal amount)`
- `FixedFeeStrategy`, `PercentageFeeStrategy`, `TieredFeeStrategy`
- `PromotionFeeStrategy`: a decorator that returns 0.00 inside the promotion
  window, otherwise delegates (uses an injectable `Clock`).
- `FeeService implements FeePort`: a `Map<String, FeeStrategy>` keyed by biller
  code; no `if/else` on biller names.
- `FeesConfiguration`: builds the strategies from `ConfigService` (FR-24).

## 6. Why it fits
A new fee rule or biller means a new class or a config line, with no change to
`PaymentServiceImpl` (hard case #8, modifiability).

## 7. Evidence (TDD)
b2a7260 (HEAD -> feature/fees-fraud-wiring, origin/feature/fees-fraud-wiring) fix: fall back to default settings so the context starts without seeded data
84cdeba fix: avoid duplicate FeePort bean and stabilize payment history test
386ac36 feat: apply configured promotion to fee strategy
705bc8e refactor: resolve fee strategies by biller code
77ae1c4 refactor: expose fee configuration as spring bean
4a8ac0c feat: add fees configuration wiring
7a5f86a refactor: enforce scale 2 and extract strategyFor in FeeService
bea78ad feat: implement FeeService as FeePort
a8b48ea refactor: validate PromotionFeeStrategy arguments and extract isActive
1d0f4bf feat: implement PromotionFeeStrategy as a decorator
3287d5a refactor: introduce FeeStrategy interface implemented by all strategies
0c681e0 refactor: validate TieredFeeStrategy constructor arguments
2b768e8 feat: implement TieredFeeStrategy
b9a1660 refactor: validate PercentageFeeStrategy constructor arguments
46e5f45 feat: implement PercentageFeeStrategy
1b02bc2 refactor: round fixed fee once in constructor