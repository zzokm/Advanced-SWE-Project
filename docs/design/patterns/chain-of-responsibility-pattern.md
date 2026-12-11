# Pattern Note: Chain of Responsibility (Fraud / Limit Checks)

## Real problem
Before holding money, PayLink must apply several independent checks: amount limits, daily limit by verification level, and velocity blocking. The brief also expects more checks later (blocked account / fraud rules). Putting all rules in one `if` block makes the payment service own policy details and makes every new rule a risky edit.

## Before
The first draft put checks directly in `PaymentService`:

```java
// Before (draft): payment service owns every rule.
if (amount < 5 || amount > 10000) { reject("limit"); }
if (spentToday + amount > dailyLimit) { reject("daily limit"); }
if (recentPayments > 5) { blockAccount(); reject("velocity"); }
// hold money...
```

This mixed orchestration with policy, made order unclear, and forced service tests to know every rule.

## AI refactoring prompt
Role: Java/Spring design reviewer.
Context: PayLink needs configurable pre-payment checks (single/daily limits, velocity block, future blocked-account rule). PaymentService should hold money only after checks pass.
Constraints: no rule may call another rule; keep rules testable in isolation; preserve existing Wallet/Payment ports.
Output: a simple Chain of Responsibility design.

## AI answer (summary) and critique
The AI suggested a chain where each rule held a reference to `next` and called it manually.

Critique: manual `next` wiring is easy to break and spreads ordering logic across classes. Since we already use Spring, an ordered list of `FraudRule` beans is simpler and keeps each rule independent. I also rejected putting velocity and limits into one class because they have different data sources and messages.

## Final code
- `src/main/java/com/paylink/payment/port/FraudRule.java` - one-rule contract.
- `src/main/java/com/paylink/payment/port/FraudContext.java` - input passed to rules.
- `src/main/java/com/paylink/payment/port/FraudCheckPort.java` - port used by `PaymentService`.
- `src/main/java/com/paylink/fraud/FraudCheckChain.java` - runs ordered rules and stops at first block.
- `src/main/java/com/paylink/fraud/PaymentLimitPolicy.java` - shared limit calculation/messages.
- `src/main/java/com/paylink/fraud/PaymentLimitFraudCheck.java` - limit rule (`@Order(1)`).
- `src/main/java/com/paylink/fraud/VelocityFraudCheck.java` - velocity rule (`@Order(2)`).

```java
for (FraudRule rule : rules) {
    FraudDecision decision = rule.evaluate(context);
    if (!decision.allowed()) {
        return decision;
    }
}
return FraudDecision.allow();
```

## Evidence
- Tests: `PaymentLimitPolicyTest` (exact FR-18 messages/ranges), `VelocityFraudCheckTest` (6th payment blocks 10 minutes), `PaymentServiceTest` (limit rejection before hold), `PaymentApiHardCase1Test` and `BillInquiryApiTest`.
- Config: `paylink.limits.*` and `paylink.fraud.velocity.*` in `application.yml`.

## Folder mapping
`com.paylink.payment.port` (`FraudCheckPort`, `FraudRule`, `FraudContext`, `PaymentLimitPort`) and `com.paylink.fraud` (`FraudCheckChain`, `PaymentLimitPolicy`, `PaymentLimitFraudCheck`, `VelocityFraudCheck`).
