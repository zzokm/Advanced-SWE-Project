# ADR-001: Hexagonal modular monolith

| Field | Value |
|---|---|
| Status | Accepted |
| Date | 2026-12-10 |
| Owner | Member B (Joy), Architecture Lead |
| Related | B1 architecture, brief sections 3.4 and 4 (Phase 2) |

## Context

PayLink must be delivered by a four-person team in three weeks, run with one `docker compose up`, and stay easy to change: new billers, new fee rules, and an ElectroCo API v2 that changes field names, currency units and request signing. The money rules (ledger, holds, idempotency, payment state machine) are the risky part and must be testable without HTTP or a real biller.

The brief requires a layered or hexagonal modular monolith first, then an event-driven or service-based evolution for Notifications and Reconciliation.

## Options considered

### Option A - Layered monolith (controller → service → repository)

- **Pros**: fastest to start; familiar Spring structure; least ceremony.
- **Cons**: business rules tend to leak into controllers and JPA entities; biller, fee and fraud code becomes hard to replace; the ElectroCo v2 change would touch the payment service; tests need Spring and a database more often.

### Option B - Microservices per module

- **Pros**: independent deployment and scaling; hard module boundaries.
- **Cons**: unrealistic for four people in three weeks; distributed transactions for hold/charge/refund; local deployment and debugging become much harder; the brief only asks for one evolution step, not a full split.

### Option C - Hexagonal modular monolith (chosen)

- **Pros**: one deployable and one database, but domain code depends only on ports; adapters can be swapped (stub biller today, ElectroCo/AquaCo/TopUpNet later); the payment core is unit-testable with fakes; module boundaries are explicit packages; a later service split is possible without rewriting the domain.
- **Cons**: more interfaces and mapping code than a CRUD layered app; the team must respect the boundaries; a single process is a single failure domain.

## Decision

Build PayLink as a **hexagonal modular monolith** in one Spring Boot application.

- Each module is a package under `com.paylink.<module>` with `domain`, `service`/`application`, `port`, `persistence` and `web` sub-packages as needed.
- The application core depends on interfaces (ports), not on JPA, HTTP clients or other modules' entities.
- Inbound adapters are REST controllers, schedulers and callback endpoints. Outbound adapters are JPA repositories, biller clients and notification providers.
- Modules are compiled together but communicate only through public ports or domain events, never through another module's persistence classes.
- Phase 2 evolves Notifications and Reconciliation with a broker or equivalent service split behind stable ports; the payment core does not change for that evolution.

Current implementation: `com.paylink.accounts`, `com.paylink.payment` and `com.paylink.fraud` follow this layout. Catalog, fees, biller integration, notifications and reconciliation are being delivered by other members in the same style.

## Consequences

- Positive: payment logic is covered by fast unit tests with fake ports; the biller stub can be replaced without touching `PaymentService`; the ElectroCo v2 change has a single intended home in the biller adapter.
- Negative: more boilerplate (port + adapter + mapper); developers can still bypass the boundary if they import another module's entity, so review must check imports.
- Follow-up: add an architecture test (ArchUnit or a package-dependency check) once all modules exist, so boundary violations fail CI instead of relying on review.
- Revisit: if Notifications/Reconciliation need independent scaling or deployment, extract them behind the existing ports as the first services.

## Links

- `docs/design/architecture/B1-architecture.md`
- `docs/adr/ADR-002-module-communication.md`
- `docs/adr/ADR-003-data-ownership.md`
