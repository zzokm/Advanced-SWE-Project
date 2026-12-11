# ADR-002: Module communication

| Field | Value |
|---|---|
| Status | Accepted |
| Date | 2026-12-10 |
| Owner | Member B (Joy), Architecture Lead |
| Related | ADR-001, ADR-003, brief sections 2.2, 3.4 and 4 |

## Context

A payment touches several modules in order: fraud checks, fee calculation, wallet hold, biller call, wallet charge or release, then a receipt notification. Some steps must be atomic with the payment record (hold and state change), while notifications and nightly reconciliation can be delayed.

The team needs a rule that is simple enough to follow now and still allows the required event-driven evolution for Notifications and Reconciliation.

## Options considered

### Option A - Synchronous HTTP calls between modules

- **Pros**: clear service boundaries; each module could be deployed separately.
- **Cons**: turns a modular monolith into a distributed system early; needs timeouts, retries, service discovery and distributed tracing for every call; hold + payment state change cannot be one local transaction; far too much work for the deadline.

### Option B - Shared database writes across modules

- **Pros**: trivial to implement; one transaction everywhere.
- **Cons**: every module becomes coupled to every table; ownership disappears; a schema change breaks unrelated modules; this is the failure mode the brief warns about.

### Option C - In-process ports now, domain events for side effects (chosen)

- **Pros**: the payment critical path stays in one local transaction; module boundaries are still explicit through Java interfaces; notifications and reconciliation can move to a broker without changing the payment core; tests use simple fakes.
- **Cons**: modules are deployed together; events are initially in-process, so delivery is not durable until the broker is added; the team must avoid calling another module's concrete service class directly.

## Decision

1. **Critical path = synchronous in-process ports.** Payment calls `FraudCheckPort`, `FeeCalculationPort`, `WalletOperations` and `BillerGatewayPort` as interfaces. These calls participate in the payment use case and fail the use case if they fail.
2. **Side effects = domain events.** Payment completion, failure/refund and `UNKNOWN` resolution publish events. In Phase 2 these events feed Notifications (SMS/email/push) and Reconciliation through a broker or an equivalent service split. Consumers must be idempotent by event/payment ID.
3. **No cross-module concrete dependencies.** A module may import another module's `api`/`port` types and IDs, never its `persistence` or internal domain entities.
4. **Callbacks are inbound adapters.** Biller callbacks enter through a dedicated endpoint, are deduplicated, and then invoke the same payment application service as the synchronous flow.

| Interaction | Style | Reason |
|---|---|---|
| Payment → Fraud, Fees, Wallet, Biller | Synchronous port | Needed before the payment can proceed; must fail the request |
| Payment → Notifications | Event | Receipt can be delayed and retried |
| Payment → Reconciliation | Event / settlement import | Nightly work, not user-facing |
| Biller → Payment callback | Inbound REST adapter | External push, deduplicated |
| Retry worker → Payment | In-process call from scheduler | Same rules as the normal flow |

## Consequences

- Positive: one transaction for hold and state; simpler local deployment; the event-driven requirement is met without destabilising payment.
- Negative: an in-process event can be lost on crash before the broker is introduced; consumers must be idempotent; a broker adds operational work (container, health, dead-letter handling).
- Mitigation: persist the payment state before publishing, make consumers idempotent, and reconcile from the database, not from the event stream.
- Revisit: when Notifications or Reconciliation need independent deployment, keep the same event names and move only the transport to the broker.

## Links

- `docs/design/architecture/B1-architecture.md`
- `docs/adr/ADR-001-architecture-style.md`
- `docs/adr/ADR-003-data-ownership.md`
