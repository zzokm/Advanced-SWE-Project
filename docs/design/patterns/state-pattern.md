# Pattern Note: State (Payment Lifecycle)

## Real problem
PayLink payments can only move through the section 2.5 lifecycle. An invalid jump (for example `UNKNOWN -> REFUNDED`, or charging before funds are held) would release or take money in the wrong situation. The rule is small but safety-critical, and it is reused by normal payment, timeout handling and retries.

## Before
The first draft handled transitions as ad-hoc checks inside the service (if current status is X then allow Y). This made it easy to forget a case and to duplicate the rule in retry/refund paths.

```java
// Before (draft): transition checks spread through the service.
if (payment.getStatus() == PaymentStatus.SENT_TO_BILLER && result == CONFIRMED) {
    payment.setStatus(PaymentStatus.COMPLETED); // no central guard
}
if (payment.getStatus() == PaymentStatus.UNKNOWN) {
    payment.setStatus(PaymentStatus.REFUNDED); // illegal by section 2.5
}
```

## AI refactoring prompt
Role: Java backend reviewer.
Context: PayLink payment states are fixed by the brief (Initiated, FundsHeld, SentToBiller, Completed, Failed, Unknown, Rejected, Refunded). Completed/Rejected/Refunded are final and Unknown must never go directly to Refunded.
Constraints: no new framework; keep domain pure Java; make invalid transitions fail loudly.
Output: a small state-machine design and unit tests.

## AI answer (summary) and critique
The AI suggested a full State-pattern class hierarchy (`InitiatedState`, `FundsHeldState`, etc.) with a common interface and Spring-managed beans.

Critique: that was more structure than the problem needs. The transition table is fixed by the brief and has no per-state behavior beyond allowed moves. A class-per-state design would add files and indirection without reducing risk. I kept the State *decision* (centralize transition rules) but implemented it as a pure transition table/validator.

## Final code
- `src/main/java/com/paylink/payment/domain/PaymentStatus.java` - states and terminal markers.
- `src/main/java/com/paylink/payment/domain/PaymentTransition.java` - allowed moves from section 2.5.
- `src/main/java/com/paylink/payment/domain/PaymentStateMachine.java` - validates/executes transitions; rejects invalid moves.
- `src/main/java/com/paylink/payment/domain/Payment.java` - domain object calls the state machine.

```java
private static final Map<PaymentStatus, Set<PaymentStatus>> ALLOWED = Map.of(
        PaymentStatus.INITIATED, EnumSet.of(PaymentStatus.FUNDS_HELD, PaymentStatus.REJECTED),
        PaymentStatus.FUNDS_HELD, EnumSet.of(PaymentStatus.SENT_TO_BILLER),
        PaymentStatus.SENT_TO_BILLER, EnumSet.of(PaymentStatus.COMPLETED, PaymentStatus.FAILED, PaymentStatus.UNKNOWN),
        PaymentStatus.UNKNOWN, EnumSet.of(PaymentStatus.COMPLETED, PaymentStatus.FAILED),
        PaymentStatus.FAILED, EnumSet.of(PaymentStatus.REFUNDED),
        PaymentStatus.COMPLETED, EnumSet.noneOf(PaymentStatus.class),
        PaymentStatus.REJECTED, EnumSet.noneOf(PaymentStatus.class),
        PaymentStatus.REFUNDED, EnumSet.noneOf(PaymentStatus.class));
```

## Evidence
- Tests: `src/test/java/com/paylink/payment/domain/PaymentStateMachineTest.java` (allowed transitions, `UNKNOWN -> REFUNDED` rejected, terminal states have no outgoing transitions).
- Hard-case coverage using the state machine: `PaymentApiHardCase1Test`, `PaymentApiHardCase2Test`, `BillerTimeoutApiTest`.

## Folder mapping
`com.paylink.payment.domain` (`PaymentStatus`, `PaymentTransition`, `PaymentStateMachine`, `Payment`).
