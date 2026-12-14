# Pattern-to-Folder Map (Phase 2)

Status is honest: a pattern is "Implemented" only when its code is on this branch; "Planned/owned by other member" means it is not claimed as delivered here.

| Pattern | Real problem | Owner | Status | Code / folder |
|---|---|---|---|---|
| State | Enforce section 2.5 payment transitions; block illegal moves such as `UNKNOWN -> REFUNDED` | Joy (Member B) | Implemented | `src/main/java/com/paylink/payment/domain/` (`PaymentStatus`, `PaymentTransition`, `PaymentStateMachine`, `Payment`); tests in `src/test/java/com/paylink/payment/domain/PaymentStateMachineTest.java` |
| Chain of Responsibility | Run independent pre-payment checks (limits, velocity, future blocked-account) without coupling PaymentService to each rule | Joy (Member B) | Implemented | `src/main/java/com/paylink/payment/port/` (`FraudRule`, `FraudContext`, `FraudCheckPort`, `PaymentLimitPort`); `src/main/java/com/paylink/fraud/` (`FraudCheckChain`, `PaymentLimitPolicy`, `PaymentLimitFraudCheck`, `VelocityFraudCheck`) |
| Strategy | Fee calculation varies by service/biller and promotions | Roaa (Fees owner) | Planned/owned by other member | Port exists: `src/main/java/com/paylink/payment/port/FeeCalculationPort.java`; temporary stub `src/main/java/com/paylink/payment/stub/PlaceholderPortConfiguration.java` (not final) |
| Adapter | Isolate ElectroCo/AquaCo/TopUpNet protocols behind one gateway | Yehia (Biller Integration owner) | ElectroCo v1 and bridge are merged; AquaCo/TopUpNet adapters and mocks are in the unmerged follow-up branch; TopUpNet callback application remains dependent on Joy/Andrew | `src/main/java/com/paylink/biller/integration/` (`BillerGateway`, `electroco/*`, `aquaco/*`, `topupnet/*`); note: `docs/design/patterns/adapter-factory-pattern.md`; payment timeout guard: `src/main/java/com/paylink/payment/biller/TimedBillerGateway.java` |
| Factory | Select the right biller adapter by biller code | Yehia (Biller Integration owner) | Factory and payment-side bridge merged in PR #23; AquaCo/TopUpNet adapters are registered in the follow-up branch | `src/main/java/com/paylink/biller/integration/BillerGatewayFactory.java`; analysis: `docs/design/patterns/adapter-factory-pattern.md` |
| Observer | Publish payment events to notifications/reconciliation without direct coupling | Andrew (Notifications/Reconciliation owner) | Planned/owned by other member | No event broker/consumer code evidenced on this branch |
| Command (supporting) | Retry a due UNKNOWN payment as an explicit operation | Joy (Member B) | Implemented (supporting) | `src/main/java/com/paylink/payment/service/PaymentService.java` (`retryUnknown`, `retryDueUnknown`); `src/main/java/com/paylink/payment/worker/PaymentRetryScheduler.java` |

Notes:
- The brief requires at least five real patterns. The team plan maps Strategy, State, Chain of Responsibility, Adapter/Factory, and Observer. This branch provides concrete evidence for State and Chain of Responsibility; other patterns must be evidenced by their owners.
- `TimedBillerGateway` is an adapter/guard around the biller port on the payment side; it does not replace the provider-specific ElectroCo/AquaCo/TopUpNet adapters.
