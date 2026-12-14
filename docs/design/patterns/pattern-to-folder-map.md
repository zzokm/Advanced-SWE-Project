# Pattern-to-Folder Map (Phase 2)

Status is honest: a pattern is "Implemented" only when its code is on this branch; "Planned/owned by other member" means it is not claimed as delivered here.

| Pattern | Real problem | Owner | Status | Code / folder |
|---|---|---|---|---|
| State | Enforce section 2.5 payment transitions; block illegal moves such as `UNKNOWN -> REFUNDED` | Joy (Member B) | Implemented | `src/main/java/com/paylink/payment/domain/` (`PaymentStatus`, `PaymentTransition`, `PaymentStateMachine`, `Payment`); tests in `src/test/java/com/paylink/payment/domain/PaymentStateMachineTest.java` |
| Chain of Responsibility | Run independent pre-payment checks (limits, velocity, future blocked-account) without coupling PaymentService to each rule | Joy (Member B) | Implemented | `src/main/java/com/paylink/payment/port/` (`FraudRule`, `FraudContext`, `FraudCheckPort`, `PaymentLimitPort`); `src/main/java/com/paylink/fraud/` (`FraudCheckChain`, `PaymentLimitPolicy`, `PaymentLimitFraudCheck`, `VelocityFraudCheck`) |
| Strategy | Fee calculation varies by service/biller and promotions | Roaa (Fees owner) | Planned/owned by other member | Port exists: `src/main/java/com/paylink/payment/port/FeeCalculationPort.java`; temporary stub `src/main/java/com/paylink/payment/stub/PlaceholderPortConfiguration.java` (not final) |
| Adapter | Isolate ElectroCo/AquaCo/TopUpNet protocols behind one gateway | Yehia (Biller Integration owner) | ElectroCo v1 contract/adapter merged; real payment routing remains missing | `src/main/java/com/paylink/biller/integration/` (`BillerGateway`, `BillerGatewayFactory`, `electroco/*`); note: `docs/design/patterns/adapter-factory-pattern.md`; payment timeout guard: `src/main/java/com/paylink/payment/biller/TimedBillerGateway.java` |
| Factory | Select the right biller adapter by biller code | Yehia (Biller Integration owner) | Factory is merged; payment-side bridge remains missing | `src/main/java/com/paylink/biller/integration/BillerGatewayFactory.java`; analysis: `docs/design/patterns/adapter-factory-pattern.md` |
| Observer | Publish payment events to notifications/reconciliation without direct coupling | Andrew (Notifications/Reconciliation owner) | Implemented for Notifications (PR pending merge) | `src/main/java/com/paylink/common/events/` (`EventPublisher`, `rabbit/RabbitEventPublisher`, `rabbit/RabbitEventConfig`); `src/main/java/com/paylink/notifications/messaging/PaymentEventListener.java`; tests in `src/test/java/com/paylink/notifications/` and `src/test/java/com/paylink/common/events/` |
| Command (supporting) | Retry a due UNKNOWN payment as an explicit operation | Joy (Member B) | Implemented (supporting) | `src/main/java/com/paylink/payment/service/PaymentService.java` (`retryUnknown`, `retryDueUnknown`); `src/main/java/com/paylink/payment/worker/PaymentRetryScheduler.java` |

Notes:
- The brief requires at least five real patterns. The team plan maps Strategy, State, Chain of Responsibility, Adapter/Factory, and Observer. This branch provides concrete evidence for State and Chain of Responsibility; other patterns must be evidenced by their owners.
- `TimedBillerGateway` is an adapter/guard around the biller port on the payment side; it does not replace the real ElectroCo/AquaCo/TopUpNet adapters.
