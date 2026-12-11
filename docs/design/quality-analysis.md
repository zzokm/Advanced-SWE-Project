# Quality analysis: performance, availability, modifiability

**Owner**: Member B (Joy), Architecture Lead  
**Date**: 2026-12-10  
**Scope**: the hexagonal modular monolith described in ADR-001, ADR-002 and ADR-003. Numbers are current measurements where they exist; everything else is an explicit expectation to verify, not a claim.

## Performance

The normal payment request is synchronous: fraud check, fee calculation, wallet hold, biller call, charge. For one wallet, the hold takes a row lock (`SELECT ... FOR UPDATE` on the wallet) before reading ledger sums, so two payments from the same wallet cannot both spend the same money. Different wallets proceed in parallel. This trades throughput per wallet for a simple correctness guarantee; a customer rarely pays two bills at the same instant, so the trade is acceptable.

Where the cost is:

- **Biller round trip** dominates request latency. The stub returns immediately, so current timings say nothing about ElectroCo/AquaCo. The real adapters need explicit connect/read timeouts and a timeout that maps to `UNKNOWN` (already the domain rule).
- **Balance queries** sum append-only ledger rows. `idx_ledger_wallet_bucket` keeps this bounded per wallet; the ledger is append-only, so a very old wallet grows without limit. Archiving or a periodic projection is the next step if a wallet exceeds a few thousand entries.
- **Payment writes**: a successful payment currently saves the payment at `INITIATED`, `FUNDS_HELD`, `SENT_TO_BILLER` and the final state, plus ledger lines. That is correct but chatty. Batching the intermediate saves into one transaction-local flush is a safe optimisation once the flow is stable.
- **Idempotency** is a unique index lookup on `payments.idempotency_key`, so duplicate submissions cost one indexed read and no biller call.
- **Retry scanning** uses `idx_payments_state_next_retry` on `(state, next_retry_at)` and a batch limit (default 50), so the 30-second scheduler does not scan the whole table.

Current evidence: 99 automated tests run locally on Java 21 in under a minute; the Docker image starts and serves health and OpenAPI calls. There is no load test or production traffic yet, so throughput and p95 latency remain unmeasured. The Phase 2 follow-up is a small k6/JMeter scenario (register, top up, pay) against the compose stack, reported with the pipeline results rather than estimated here.

## Availability

The local stack is one application container and one PostgreSQL container, both with health checks and restart policies. That is a single point of failure: if the database or the single app instance is down, payments stop. The design limits the damage rather than pretending to be highly available:

- **Money safety over availability.** A hold is committed before the biller is called. If the app dies after the biller call, the payment is `UNKNOWN` with the money still held; the retry worker and reconciliation resolve it. It never silently charges twice or loses the hold.
- **Idempotency** lets a client retry a failed request safely; the same key returns the stored result.
- **Timeout path**: no answer from the biller becomes `UNKNOWN`, retried after 1, 5 and 15 minutes, then left for reconciliation. It is never auto-refunded from `UNKNOWN`; only reconciliation can move it to `FAILED` and release the hold.
- **Recovery**: Flyway migrations run at startup and `ddl-auto: validate` fails fast on a schema mismatch. Actuator health covers the database and disk.
- **Not yet present**: multiple app instances, database replication/failover, a circuit breaker around biller calls, and durable event delivery. In-process events are lost on a crash before the broker exists; consumers must therefore reconcile from the database, not from the event stream.

Expected behaviour under failure is tested at the unit/API level (timeout, conflict, insufficient funds, velocity block), not under real infrastructure failure. A compose-level chaos check (stop PostgreSQL mid-payment) is a Phase 2 follow-up.

## Modifiability

This is the strongest part of the choice:

- **ElectroCo v2** changes field names, pounds to piasters and request signing. Only `biller-integration/infrastructure/electroco` and its mapper should change; `PaymentService` sees `BillerGatewayPort` and `BillerPaymentResult` in EGP. The change request can therefore list a small, isolated file set.
- **Fees** are behind `FeeCalculationPort`. A new fixed/percentage/tiered rule is a new strategy plus configuration, not a payment change. Today the port is served by a clearly marked `0.00` stub until the Fees module lands.
- **Fraud** uses `FraudCheckPort`; the velocity rule already reads its thresholds from `paylink.fraud.velocity.*`. Daily-limit and blocked-account rules can be added as a chain without touching payment.
- **Persistence and transport** are adapters. The JPA adapter can be replaced, and the REST controller is separate from the payment application service.
- **Data ownership** (ADR-003) keeps migrations and tables assigned to one module, which is what makes a later extraction of Notifications or Reconciliation realistic.

Costs: more interfaces and mapping code; a developer can still bypass a port by importing another module's entity, so review and a future ArchUnit test are required; one schema means a careless migration can still affect several modules.

## Summary

| Quality | Current state | Main risk | Next action |
|---|---|---|---|
| Performance | Correct but unmeasured; per-wallet lock and append-only sums | Biller latency, ledger growth | Load test the compose stack; add biller timeouts; consider ledger projection |
| Availability | Single app + single database, safe `UNKNOWN` recovery | One process and one database | Add broker-backed events, circuit breaker, then replication |
| Modifiability | Strong ports, isolated biller adapter, owned tables | Boundary discipline | ArchUnit test; complete catalog/fees/biller adapters |

## Links

- `docs/adr/ADR-001-architecture-style.md`
- `docs/adr/ADR-002-module-communication.md`
- `docs/adr/ADR-003-data-ownership.md`
- `docs/design/architecture/B1-architecture.md`
