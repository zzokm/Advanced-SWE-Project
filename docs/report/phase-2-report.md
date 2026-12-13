# PayLink - Phase 2 Final Report (living draft)

**Status**: draft for team assembly, 2026-12-10. Section owners fill the marked gaps before the `final` tag.  
**Repository**: `zzokm/Advanced-SWE-Project`  
**Team**: Roaa Abdelfatah (A), Joy Magdy (B, Architecture Lead), Yehia Elzokm (C), Andrew Remon (D).

> This is the working master for the 15-page PDF. It reports only what is merged or running on the `joy` branch; unfinished items are listed as gaps, not as delivered features.

## 1. Executive summary

PayLink is a bill-payment and wallet backend built as a hexagonal modular monolith in Java 21 / Spring Boot 3.3, with PostgreSQL, Flyway and Docker Compose. The customer, wallet, ledger, top-up and payment slices run end to end against PostgreSQL. Payments implement the section 2.5 state machine, idempotency, hold-before-biller, timeout to `UNKNOWN`, refund after `FAILED`, the FR-19 velocity rule and the 1/5/15-minute retry schedule.

At the time of this draft the repository has 138 automated tests, a green Spotless check, a working OpenAPI document and a Docker image that starts with its database. Catalog, fees, real biller adapters, notifications, reconciliation and the ElectroCo v2 change are still with their owners; the report marks them as gaps rather than claiming them.

## 2. Architecture overview

The system is one deployable with module packages, not a distributed system:

```text
REST controllers, schedulers, callbacks        (inbound adapters)
                    |
     application services / domain rules        (core: wallet, payment, fraud)
                    |
        ports (interfaces between modules)
                    |
JPA adapters, biller adapters, providers        (outbound adapters)
```

Current modules:

| Module | Responsibility | Status in this branch |
|---|---|---|
| Accounts & Wallet | Customers, wallets, append-only ledger, holds, top-ups, history | Implemented |
| Payment Processing | Payment lifecycle, idempotency, hold/charge/release, retry, OpenAPI | Implemented |
| Fraud Checks | Velocity block (FR-19) behind `FraudCheckPort` | Implemented (velocity only) |
| Biller Catalog | Billers, services, limits | Tables only; API owned by another member |
| Biller Integration | One adapter per biller, timeout/callback handling | Temporary stub only |
| Fees & Commissions | Fee strategies and agent commission | Temporary `0.00` stub only |
| Notifications | SMS/email/push with retries | Not merged |
| Reconciliation | Settlement import and difference report | Not merged |

Boundaries follow ADR-001 and ADR-003: the payment core imports ports, IDs and its own domain only; another module's JPA entity is never reused. The full module table and public interfaces are in `docs/design/architecture/B1-architecture.md`.

## 3. Key flows

### Pay a bill

1. `POST /api/v1/payments/inquiry` asks the biller for the bill and returns the fee (from `FeeCalculationPort`), the total and the remaining daily limit. It creates no payment, hold or ledger entry; a bill outside 5.00-10,000.00 EGP or a total over the daily limit answers `422`, and a biller failure answers `502`.
2. `POST /api/v1/payments` requires `Idempotency-Key`. A repeat with the same payload returns the stored result; the same key with a different payload returns `409`.
3. The payment is stored as `INITIATED` with an exact `BigDecimal` bill, fee and total.
4. The fraud chain runs the limit rule (5.00-10,000.00 EGP per payment, 5,000.00/30,000.00 EGP per day) and then the velocity rule; a blocked account becomes `REJECTED`.
5. The wallet hold locks the wallet row, checks ledger-derived available balance, and records `HOLD_CREATED` in `HELD`. Insufficient funds becomes `REJECTED`.
6. The state moves to `FUNDS_HELD`, then `SENT_TO_BILLER`, before the biller call. The biller receives only the bill amount; the service fee is PayLink's income.
7. A biller confirmation captures the hold and moves to `COMPLETED`; a refusal moves to `FAILED` and releases the hold, then `REFUNDED`; no answer within the configured 10 seconds moves to `UNKNOWN` with the money still held. The timeout is enforced by `TimedBillerGateway`, which wraps every biller adapter, so no adapter can forget it.

### UNKNOWN handling

`UNKNOWN` is re-queried after 1, 5 and 15 minutes. After three attempts it stops and waits for reconciliation. Reconciliation/support may mark it `FAILED`, which releases the hold and moves to `REFUNDED`. `UNKNOWN` never goes directly to `REFUNDED`.

### Money invariants

- Balances are sums over append-only `ledger_entries` split into `AVAILABLE` and `HELD`; no balance column is overwritten.
- Every hold is unique per payment (`uq_holds_payment`) and every ledger operation is unique per wallet/correlation/type/bucket/direction (`uq_ledger_idempotency`).
- All amounts are `DECIMAL(18,2)`/`BigDecimal`; no floating point.

## 4. Decisions and quality

| ADR | Decision | Main alternative rejected |
|---|---|---|
| ADR-001 | Hexagonal modular monolith, one deployable | Layered CRUD; microservices |
| ADR-002 | Synchronous ports on the payment path; events for notifications/reconciliation | Inter-module HTTP; shared-table writes |
| ADR-003 | One schema, one owner per table, access through ports | Shared tables; schema/database per module |

The performance, availability and modifiability analysis is in `docs/design/quality-analysis.md`. In short: payment safety is prioritised over availability (hold before biller, `UNKNOWN` recovery), performance is correct but unmeasured (no load test yet), and modifiability is strong at the biller/fee boundaries but still depends on review discipline.

## 5. Design patterns

| Pattern | Real problem | Where | Status |
|---|---|---|---|
| State | Only the section 2.5 transitions are legal | `PaymentStateMachine`, `Payment` | Implemented, unit-tested |
| Adapter | Hide JPA, HTTP biller protocols and payment persistence | `JpaPaymentRepositoryAdapter`, biller adapters | Payment adapter implemented; biller stub only |
| Strategy | Fee rules vary by service/biller and must change without redeploying code | `FeeCalculationPort` | Port implemented; strategies owned by Fees module |
| Command | Retry an `UNKNOWN` payment as a repeatable operation | `PaymentService.retryUnknown`, `PaymentRetryScheduler` | Implemented |
| Chain of Responsibility | Blocked account, daily limit, velocity as separate checks | `FraudCheckChain`, `PaymentLimitFraudCheck`, `VelocityFraudCheck` | Implemented: limits + velocity |
| Decorator | Enforce one timeout rule for every biller adapter | `TimedBillerGateway` | Implemented, unit-test and API-tested |
| Observer | Payment events drive SMS/email without coupling payment to providers | Planned domain events | Not merged |

Each pattern still needs its one-page note (problem, code before, AI refactoring prompt and answer, critique, final code, folder mapping). **Owner: each module owner; assembly: Member B.** Do not present a pattern as delivered until its code is merged.

## 6. API

OpenAPI: `/v3/api-docs`; Swagger UI: `/swagger-ui.html`.

| Method | Path | Status |
|---|---|---|
| `POST` | `/api/v1/customers` | Implemented |
| `GET` | `/api/v1/wallets/{walletId}/balance` | Implemented |
| `GET` | `/api/v1/wallets/{walletId}/transactions` | Implemented |
| `POST` | `/api/v1/wallets/{walletId}/top-ups` | Implemented |
| `POST` | `/api/v1/payments` | Implemented |
| `POST` | `/api/v1/payments/inquiry` | Implemented |
| `GET` | `/api/v1/payments/{paymentId}` | Implemented |
| `GET` | `/api/health` | Implemented |

The brief asks for at least 20 documented endpoints. Catalog, fees, biller callbacks, notifications, reconciliation and admin/support endpoints must add the rest; this is a gap, not a completed requirement.

## 7. Tests and hard cases

138 tests pass locally on Java 21 (`mvnw clean test`). Suites cover ledger arithmetic, wallet holds/capture/release, concurrent duplicate registration, top-up conflicts, payment state transitions, idempotent initiation, write-conflict replay, timeout, retry due/not-due, refund, limits, velocity, biller-timeout wrapping, inquiry API, controller validation, the biller receiving the bill amount rather than the total, and hard cases #1/#2 at the API level.

| # | Hard case | Evidence | Status |
|---|---|---|---|
| 1 | Same payment twice | `PaymentApiHardCase1Test`: one payment, one charge, replay | Covered |
| 2 | Biller takes 12 seconds | `PaymentApiHardCase2Test` and `BillerTimeoutApiTest`: 10-second timeout returns `UNKNOWN`, money stays held, no 12-second wait | Covered |
| 3 | AquaCo refuses | Service-level refusal/refund test exists; no AquaCo adapter or SMS assertion | Partial |
| 4 | Two payments, one balance | Wallet locking exists; no dedicated concurrent payment test yet | Gap |
| 5 | SMS provider down | Notifications module not merged | Gap |
| 6 | Duplicate TopUpNet callback | Callback endpoint not merged | Gap |
| 7 | Settlement lists a `FAILED` payment | Reconciliation not merged | Gap |
| 8 | Add a new biller | Port exists; real adapter/config path not proven | Partial |

Coverage above 70% on domain logic is required and must be reported by CI. **Coverage reporting is not yet configured; owner: Member C.** Do not claim the threshold until the pipeline publishes the number.

## 8. Pipeline and local deployment

`.github/workflows/ci.yml` currently: checkout, JDK 21, `spotless:check`, `mvn clean test`, `mvn package -DskipTests`, Docker image build, `docker compose up -d`, health check on `/api/health`, teardown. This matches the Phase 1 foundation and runs on `main` and `feature/**`.

Gaps against Phase 2: no coverage report, no image publish, no local deploy on `main`, no rollback step, and the workflow does not trigger on `joy`. **Owner: Member C.**

Local run is documented in `README.md`: `docker compose up -d --build`, health at `/actuator/health`, OpenAPI at `/v3/api-docs`.

## 9. ElectroCo API v2 change request

Not implemented in this branch. The intended change surface is `biller-integration/infrastructure/electroco` plus its mapper and signing configuration: field renames, pounds to piasters at the adapter boundary, and request signing. The payment domain must continue to see EGP amounts and `BillerGatewayPort`. The report must list the exact changed files and show that accounts, payment domain, fees and fraud did not change. **Owner: Member D/Biller Integration; assembly: Member B.**

## 10. AI use

The prompt log has 35 entries: 27 accepted, 8 fixed or rejected. Phase 2 examples worth reporting:

- The first payment persistence attempt could not restore later states; fixed with an explicit `Payment.rehydrate` factory instead of replaying the state machine.
- Review of the merged wallet PR found two 500-level defects (duplicate-phone race, reused top-up reference); both became `409` responses with regression tests.
- Documentation and stub comments drifted after the fraud stub was replaced; corrected in the README and configuration comments.
- Honest limitation: several entries were accepted on the first answer, so the report must not pretend the log is full of dramatic failures.

Numbers for the report: 35 entries, 8 fixed/rejected, 138 tests, 5 ADRs, 5 migrations (V1, V101, V102, V103, V110).

## 11. Demo video outline (8 minutes)

1. `docker compose up -d --build`, show healthy app and database (1 min).
2. Register, top up, pay a bill, show `COMPLETED` and balance (2 min).
3. Replay the same idempotency key; show the same payment and one charge (1 min).
4. Trigger a refusal or timeout; show `FAILED`/`REFUNDED` or `UNKNOWN` with held money (2 min).
5. Show `/v3/api-docs`, the test report and the CI run (1 min).
6. Show the ElectroCo v2 diff and state that other modules are unchanged (1 min).

## 12. Known gaps before the `final` tag

- Real biller adapters and the ElectroCo v2 change; remove `PlaceholderPortConfiguration`.
- Fees module and strategy tests; replace the `0.00` fee stub.
- Catalog API validation before payment; currently only the database foreign key.
- Notifications, reconciliation and their event-driven evolution.
- Hard cases #4, #5, #6, #7 and the full #3/#8 evidence.
- Coverage above 70% reported by CI, deploy/rollback, rollback documentation.
- Remaining API endpoints to reach 20; pattern notes; final PDF and demo video.

## Appendix - document map

| Topic | File |
|---|---|
| Architecture | `docs/design/architecture/B1-architecture.md` |
| ADRs | `docs/adr/ADR-001..003` |
| Quality analysis | `docs/design/quality-analysis.md` |
| Payment state diagram | `docs/design/plantuml/B3-payment-state.puml` |
| ER diagram | `docs/design/plantuml/D3-er-diagram.puml` |
| Requirements and stories | `docs/requirements/` |
| Prompt log | `docs/prompt-log.md` |
| README / run instructions | `README.md` |
