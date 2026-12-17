# Strategy pattern: service fees

**Owner:** Roaa

## Problem
Each service has its own fee rule: fixed (electricity, water), percentage (mobile) and
tiered (internet). One method full of `if` statements must be edited for every new rule.

## Before (illustration)
```java
if (category == ELECTRICITY || category == WATER) fee = fixed;
else if (category == MOBILE_TOPUP) fee = max(amount * rate, minimum);
else fee = amount <= threshold ? low : high;
```

## Final code
- `fees/strategy/FeeStrategy`: the shared interface, `feeFor(billAmount)`
- `FixedFeeStrategy`, `PercentageFeeStrategy`, `TieredFeeStrategy`: one rule each
- `fees/service/FeeService`: chooses the strategy and applies promotions

## Trade-off
More classes, but each rule can be changed and tested alone.

## AI prompt and answer
No refactoring prompt was recorded when the fee classes were first
written. The design was reviewed afterwards with Claude Sonnet 5.5
(2026-12-14). The review request was informal and is not quoted here.

Summary of the review: keeping one class per fee rule is appropriate.
FeeService selects the rule from a map and applies promotions
separately.

## My critique
Three small strategy classes are sufficient. Adding a factory or a
Spring bean for each rule would add code without a clear benefit.
- Adding a service category still requires changes to ServiceCategory
  and FeeService, so the design is only partly open for extension.
- Strategies are built once at startup, so a change to a fee value
  requires a restart. FR-24 (editing fees without redeploying) is not
  yet met.