# PayLink — Phase 2 Final Report

**Team:** Roaa Abdelfatah (A), Joy Magdy (B), Yehia Elzokm (C), Andrew Remon (D)  
**Repository:** `zzokm/Advanced-SWE-Project`  
**Evidence snapshot:** 2026-12-18, repository head `55fd2ff` on `main` (same commit as local branch `joy`)  
**Scope:** Final report required by the brief: architecture overview, pattern catalogue, test and coverage results, pipeline description, and honest lessons about AI use with numbers from `docs/prompt-log.md`. It also records the registered final-report evidence for the ElectroCo v2 isolation and the one-page deployment comparison.  
**Source note:** The assignment PDF cannot be read by this model, so the authoritative digitized brief in `Project Context/PayLink Year Work Project - Student Brief.md` was used. This report incorporates Andrew Remon's existing contribution in `docs/report/andrew-phase-2-contribution.md` and the repository state pulled on 2026-12-18.

---

## 1. Executive summary

PayLink is a bill-payment and wallet backend: customers top up a wallet, inquire about utility bills, pay through one of three mock billers, receive notifications, and are reconciled against daily settlement files. Phase 2 delivered the backend money rules, a React web frontend, a RabbitMQ event path, support/admin tooling, signed biller integrations, a Docker Compose stack and a GitHub Actions pipeline.

The architecture remains a **hexagonal modular monolith** (ADR-001) with one Spring Boot application and PostgreSQL. The payment critical path stays synchronous and transactional through ports; notifications and reconciliation use domain events over RabbitMQ (ADR-002 and ADR-004). Money is exact decimal and balances are derived from an append-only ledger; payment states follow the brief's section 2.5 machine, and `Unknown` never becomes refundable automatically.

At the evidence snapshot, the Phase 2 tracker marks most shared backend, frontend, event, notification, reconciliation, support and deployment tasks complete on merged `main`. Remaining incomplete items are full refunds (`FR-27`), independent performance measurement (`U-PERF-01`), independent clean-clone acceptance (`U-CLEAN-01`) and some acceptance-slice sign-offs. Open approval items are recorded as mock-contract or header-auth decisions, not as externally verified provider facts.

**Evidence boundary:** all `main` merge commits through `55fd2ff` were read after the latest pull. Tracker numbers cite main CI runs; unmerged PR work is described as unmerged only. This report does not claim a green pipeline for any open PR after the final pull unless that CI result is present in the repository evidence.

---

## 2. Architecture overview

### 2.1 System shape

```text
                    ┌──────────────────────── React frontend ────────────────────────┐
                    │  customer bill pay, payment details, notifications, admin UI   │
                    └───────────────────────────────► REST /api/v1 ──────────────────┘
                                                       │
                    ┌──────────────────────────────────▼──────────────────────────────┐
                    │                 PayLink Spring Boot modular monolith             │
                    │  accounts  payment  fraud  biller  fees  notifications  support  │
                    │  audit     preview  reconciliation  common  config                │
                    └───────────┬──────────────────────┬──────────────────────┬────────┘
                                │ ports + local tx     │ events after commit  │ audit in tx
                                ▼                      ▼                      ▼
                        PostgreSQL / Flyway       RabbitMQ exchange       audit_log
                         ledger + payment           │       │
                         state + idempotency        │       └── reconciliation queue
                                                    └── notifications queue → retry/DLQ
                    ┌──────────────────────────────────────────────────────────────────┐
                    │ Docker Compose mocks: ElectroCo (JSON/v1+v2), AquaCo (XML),      │
                    │ TopUpNet (REST + signed callback) with settlement CSV exports     │
                    └──────────────────────────────────────────────────────────────────┘
```

The application modules are visible in `src/main/java/com/paylink`: `accounts`, `audit`, `biller`, `common`, `config`, `fees`, `fraud`, `notifications`, `payment`, `preview`, `reconciliation` and `support`. Tests mirror the same modules and add an `integration` package.

### 2.2 Decisions that shaped Phase 2

| Decision | Choice | Evidence / consequence |
|---|---|---|
| ADR-001 architecture style | Hexagonal modular monolith | One deployable, one database, domain depends on ports; biller adapter changes do not enter the payment core. |
| ADR-002 module communication | Synchronous ports on critical path, events for side effects | Hold/state changes stay local and transactional; notifications/reconciliation can move behind a broker without rewriting payments. |
| ADR-003 data ownership | One PostgreSQL schema, one owner per table, immutable IDs across modules | Accounts owns ledger/holds; payment owns `payments`; balances are never overwritten columns. |
| ADR-004 event broker | RabbitMQ with durable queues, dead-letter handling and publish after commit | Notification failures cannot block payments; consumers are idempotent by event/payment ID; audit deliberately stays in the database transaction. |
| ADR-005 support/admin authorization | Trusted `X-Actor-Id` / `X-Actor-Role` headers with 401/403 checks and audit attribution | Role criteria are testable with little code; this is **not authentication** and must not be exposed as a production trust boundary. |

### 2.3 Payment money and state path

The payment flow follows inquiry → validate active catalog service and configured inputs → fraud/limit chain → hold funds → call biller → charge or release → publish outcome after state is stored. A biller timeout produces `Unknown` with funds still held. A TopUpNet callback is accepted only with a valid HMAC-SHA256 signature over the raw body in `X-TopUpNet-Signature`; duplicate event IDs are acknowledged without a second state transition or money movement. `retryUnknown` is query-only: it records `RETRY` audit/events and reschedules at 1, 5 and 15 minutes while keeping funds held until a definite answer arrives.

### 2.4 Events and asynchronous modules

After the payment transaction commits, `RabbitEventPublisher` publishes to `paylink.events`. The notifications queue feeds `PaymentEventListener`, which routes by event name to `PaymentNotificationService`; the three delivery channels (SMS, email, push) are stubs behind a provider port. A failed send is retried three times (four attempts total) and then marked `UNDELIVERED` with a reason; duplicate keys prevent duplicate sends. The reconciliation queue feeds `SettlementReceivedListener`; reconciliation compares settlement rows with database payments and produces discrepancy reports. Audit is intentionally not on the broker path: money and audit records share the same transaction so an event loss cannot erase an audit record.

### 2.5 Biller integration evolution

ElectroCo v1, AquaCo XML and TopUpNet REST adapters are behind `BillerGateway`; `BillerGatewayFactory` selects by normalized provider code and `PaymentBillerAdapter` resolves catalog UUIDs to provider adapters. ElectroCo v2 adds signed requests and exact piaster conversion; its field names and signature are a project mock contract, not a verified external specification. AquaCo has no status-query contract, so indeterminate outcomes remain `Unknown`. One unavailable biller does not interrupt another biller's flow (hard case #8). Team ratification of the mock contracts remains open under the register decisions.

---

## 3. Pattern catalogue

The brief requires at least five real patterns. The table below is traceable to the pattern notes and code folders. Statuses are honest: all listed patterns are implemented on `main`; the supporting notes record where AI's first answer was rejected or simplified.

| Pattern | Problem it solves | Implementation / evidence | Trade-off or limit |
|---|---|---|---|
| **State** | Enforce section 2.5 transitions; block illegal moves such as `Unknown → Refunded`. | `payment/domain/PaymentStatus.java`, `PaymentTransition.java`, `PaymentStateMachine.java`, `Payment.java`; `PaymentStateMachineTest`. | AI proposed a class-per-state Spring hierarchy; the team kept a pure Java transition table because behaviour is fixed and small. |
| **Chain of Responsibility** | Run independent pre-payment checks (limits, velocity, blocked accounts) without coupling `PaymentService` to each rule. | `payment/port/FraudRule`, `FraudContext`, `FraudCheckPort`; `fraud/FraudCheckChain`, `PaymentLimitFraudCheck`, `VelocityFraudCheck`. | AI proposed manual `next` references; ordered Spring beans are simpler and keep rules independent. |
| **Strategy** | Select fixed, percentage, tiered and promotional fee rules by service. | `fees/strategy/FeeStrategy` + fixed/percentage/tiered implementations; `fees/service/FeeService`. | Three classes are enough; adding a service category still edits `ServiceCategory`/`FeeService`. Runtime editing (`FR-24`) is handled by support configuration, not by swapping strategy beans. |
| **Adapter** | Isolate ElectroCo JSON, AquaCo XML and TopUpNet REST/callback protocols. | `biller/integration/BillerGateway`, provider adapters, `TimedBillerGateway`, `PaymentBillerAdapter`; adapter tests and mock contracts. | Protocol details are mock contracts; AquaCo query status is deliberately absent and unresolved payments stay `Unknown`. |
| **Factory** | Choose an adapter by normalized biller code from catalog UUIDs. | `biller/integration/BillerGatewayFactory`; catalog bridge merged through PR #23 and refreshed by PR #27. | Unknown codes fail explicitly; a new biller still needs an adapter registration. |
| **Observer** | Notify customers and reconciliation after payment outcomes without payment knowing the listeners. | `common/events/EventPublisher`, `rabbit/RabbitEventPublisher`, `rabbit/RabbitEventConfig`; `notifications/messaging/PaymentEventListener`; `reconciliation/messaging/SettlementReceivedListener`. | Broker failure after commit is logged but the event can be lost; reconciliation reads the database, so it can repair gaps. Notification retry waits inside the consumer at this scale. |
| **Command (supporting)** | Represent a due `Unknown` status query as an explicit operation. | `payment/service/PaymentService.retryUnknown` / `retryDueUnknown`; `payment/worker/PaymentRetryScheduler`. | Query-only: it does not refund or charge; it records `RETRY` audit/events and reschedules. |

Pattern notes are in `docs/design/patterns/`, including the folder map and ADR links. The catalogue maps directly to brief sections 2.2, 2.4 and 3 and the member pattern tasks (`J-PAT-01`, `R-STR-01`, `Y-PAT-01`, `A-TDD-01`).

---

## 4. Test and coverage results

### 4.1 Test inventory and execution evidence

| Layer | Representative tests | What they prove |
|---|---|---|
| Payment domain/service | `PaymentStateMachineTest`, idempotency tests, unknown retry tests, callback state tests | Section 2.5 transitions, `Idempotency-Key` replay, 1/5/15-minute query retries, signed success/failure/duplicate callbacks, funds kept on timeout. |
| Wallet and ledger | wallet ledger/concurrency tests, balance and hold/release/charge tests | Ledger-derived exact-decimal balances, concurrent hold protection (hard case #4), no negative balance. |
| Biller adapters | `ElectroCoGatewayTest`, AquaCo XML/refusal tests, TopUpNet adapter/callback tests, biller isolation test | Timeout mapping, safe XML parsing, accepted/timeout/refusal handling, HMAC verification, duplicate callback audit, one biller outage not blocking another (hard cases #3, #6, #8). |
| Events / notifications / reconciliation | `PaymentEventListenerTest`, `PaymentNotificationServiceTest`, `NotificationRetryTest`, `RabbitEventPublisherTest`, `RabbitEventConfigTest`, `SettlementReceivedListenerTest` | Event routing, one message per channel, 3 retries then `UNDELIVERED`, publish-after-commit, durable queues/DLQ, discrepancy reporting (hard cases #5 and #7). |
| Cross-module / integration | `CrossModuleAdaptersIntegrationTest`, `PaymentEventsAuditIntegrationTest`, `TopUpNetCallbackIntegrationTest` | Real adapters wired together, support search and daily totals, event/audit rows, callback audit. |
| Stack acceptance | `scripts/compose_journey.py`, `compose_rollback_rehearsal.py`, frontend Playwright fixture E2E | Register/top-up/inquiry/pay, support lookup, admin totals, asynchronous settlement report, browser E2E, rollback health recovery. |
| Mock contracts | Python unittest suites under `mocks/electroco`, `mocks/aquaco`, `mocks/topupnet` | Mock protocol behaviour used by CI before container startup. |

The repository has 79 `*Test.java` files under `src/test/java`. A local clean verification after the callback/retry work reported **337 tests, 0 failures, 0 errors, 4 Testcontainers skipped**; Spotless, coverage and packaging passed. Later pulls added frontend and documentation work; the tracker records main CI run **#50065002100** as passing backend, frontend, browser/accessibility and Compose/rollback checks. A subsequent main run **#50195279339** failed the Firefox accessibility check during sidebar animation, and PR #54 fixed the wordmark and animation wait; PR CI **#50198381191** passed on `1033f45`. After the final pull, the merge of PR #54/#55 is on `main` at `55fd2ff`, but this report does not infer a fresh CI number for that exact merge beyond the numbers cited in the tracker.

### 4.2 Coverage gate

`pom.xml` configures JaCoCo with a **70% line coverage** rule (`LINE`, `minimum 0.70`) and CI uploads `target/site/jacoco/` as an artifact on every backend run. The tracker marks `UA-CI-01` complete: main CI #50065002100 passed the backend coverage gate, frontend checks and Compose. No separate per-member coverage percentage is claimed; the shared gate is the evidence.

### 4.3 TDD evidence

Two test-first sequences are preserved:

- **Notification retry (A-TDD-01):** red `d58fdf5`, green `9b341e9`, cleanup `a414bd8`, documented in `docs/testing/notification-retry-tdd-evidence.md`.
- **ElectroCo timeout (Y-TDD-01):** red `6017056`, green `0165ef2`, cleanup `2160a52`, documented in `docs/testing/electroco-timeout-tdd-evidence.md`. The note explicitly says this sequence does not claim the original implementation was test-first; it covers HTTP 408/504 mapping to `BillerTimeoutException`.

The payment-state TDD note (`J-TDD-01`) and ledger-balance TDD note (`R-TDD-01`) remain incomplete in the tracker; this report does not claim them.

### 4.4 Hard cases #1–#8

The eight brief hard cases are covered by the test layers above: (1) idempotent payment and no double charge, (2) timeout → `Unknown` with held funds and query-only retries, (3) AquaCo delay/refusal, (4) concurrent hold protection, (5) notification failure → retry → `UNDELIVERED`, (6) duplicate TopUpNet callback, (7) settlement discrepancy report, (8) biller isolation. Cases #1/#2, #3/#6/#8, #4 and #5/#7 are owned by Joy, Yehia, Roaa and Andrew respectively in the tracker.

---

## 5. Pipeline description

`.github/workflows/ci.yml` is a path-filtered GitHub Actions pipeline:

1. **Detect Changed Components** — `dorny/paths-filter` sets `backend`, `frontend` and `infra` outputs. Backend paths include `src/**`, `pom.xml`, Dockerfile, wrapper files and `mocks/**`; frontend is `frontend/**`; infra includes Compose, scripts and the workflow itself.
2. **Backend CI** — runs on pushes or relevant PR changes. JDK 21 (Temurin) with Maven cache; `mvn spotless:check`; `mvn clean verify` (unit/integration tests plus the 70% JaCoCo gate); uploads JaCoCo HTML; `mvn package -DskipTests`.
3. **Frontend CI** — Node from `frontend/.node-version`; `npm ci`, `npm run lint`, `npm run typecheck`, `npm test`, `npm run build`; uploads coverage.
4. **Frontend E2E fixture** — installs Chromium, Firefox and WebKit and runs `npm run test:e2e` with uploaded Playwright evidence.
5. **Compose integration and rollback** — validates both Compose files, runs the three mock contract unittest suites, builds images, starts the stack with health waits, checks the API health endpoint, runs `scripts/compose_journey.py`, runs application and frontend rollback rehearsals, runs live browser payments on desktop and phone, then tears down Compose volumes. CI-only secrets configure ElectroCo v2 signing and TopUpNet callback HMAC; no real secrets are committed.
6. **Concurrency and failure handling** — cancellation groups prevent duplicate runs for the same ref; artifacts are uploaded with `if: always()`; Compose logs are collected on failure.

Deployment evidence in the tracker: Dokploy deployed main `1943227`; authenticated homepage, billers and preview account returned HTTP 200; `docker-compose.dokploy.yml` uses non-default credentials supplied at deploy time. Runtime local setup is two commands from the README: `docker compose up -d --build`, then `python scripts/compose_journey.py`.

---

## 6. Deployment comparison and ElectroCo v2 isolation

### 6.1 One-page local-versus-two-cloud comparison

This is a qualitative assessment from the repository evidence; no cloud price quotes or provider SLAs were collected, so no invented cost numbers are given.

| Option | Cost | Scaling | Risk |
|---|---|---|---|
| **Local Docker Compose (current)** | Lowest: one machine runs app, PostgreSQL, RabbitMQ and three mocks; no cloud subscription. `docker compose up -d --build` plus `python scripts/compose_journey.py` is the documented path. | Vertical scaling only on one host; enough for the 100 payments/second target only if the host has capacity, which has not been measured (`U-PERF-01`). | Best for grading and demo; no public trust boundary, no backups, host failure stops everything. Trusted `X-Actor-*` headers are acceptable only here. |
| **Virtual machine (IaaS)** | Paid VM plus optional managed backup; Docker Compose and secrets are moved onto the VM, and a reverse proxy/TLS adds setup. | Vertical scaling by resizing the VM; horizontal scaling would need clustering that the current single Compose app does not provide. | More realistic hosting and public access, but the team owns OS patching, secret storage, DB backups and deployment mistakes. The header-auth limitation must be replaced before exposure. |
| **Managed container service** | Image registry, container runtime, managed PostgreSQL/RabbitMQ and observability cost more than a VM; pricing is provider-specific and not evidenced here. | Horizontal app replicas and managed database/broker scaling are possible because the application is stateless apart from PostgreSQL and RabbitMQ. | Lowest operational burden for scaling and recovery, but highest configuration complexity, cloud lock-in and secret/IAM risk. Deployment is not evidenced in this repository; Dokploy on a host is the demonstrated middle ground. |

**Conclusion:** local Compose is the correct delivery and grading environment; a VM is the smallest credible public deployment; a managed container service is the future scaling path once authentication, secrets and observability are production-grade. Dokploy deployment evidence in the tracker shows authenticated pages returning HTTP 200 on main `1943227`, but it does not prove a public cloud service or external provider integration.

### 6.2 ElectroCo v2 changed-file inventory

The v2 change was absorbed inside Biller Integration: `ELECTROCO_VERSION=v2` selects signed requests, and the default remains v1. Inquiry signs `meterId`; payment sends `amountPiasters` from exact decimal EGP × 100 and signs `paymentReference + "\n" + meterId + "\n" + amountPiasters` with HMAC-SHA256 in `X-ElectroCo-Signature`; status query signs the payment reference. Keys stay outside source control. External ElectroCo specifications remain unverified; this is a project mock contract approved for implementation on 2026-12-17.

Merged in PR #46, with signed CI journeys added in PR #50. Exact changed files:

- `src/main/java/com/paylink/biller/integration/electroco/ElectroCoGateway.java`
- `src/main/java/com/paylink/biller/integration/electroco/ElectroCoProperties.java`
- `src/main/resources/application.yml` and `src/main/resources/application-docker.yml`
- `mocks/electroco/server.py` and `docker-compose.yml`
- `src/test/java/com/paylink/biller/integration/electroco/ElectroCoGatewayTest.java`

Contract tests cover canonical signatures, integer conversion, missing keys and fractional piasters. The payment core was not changed for the wire-format change.

---

## 7. Lessons about AI

### 7.1 Numbers from the prompt log

`docs/prompt-log.md` contains **104 dated prompt entries**. Grouping by the `Author` value gives 47 for Yehia Elzokm and 6 for Yehia (53 combined), 22 for Joy, 8 for Andrew Remon and 8 for Andrew (16 combined), 6 for Roaa, 3 for Kizara71, 3 for Copilot and 1 for Copilot Agent Merge. Verdict strings are recorded honestly: **64 rows contain `Accepted`**, **35 rows contain `Fixed`**, and 0 rows have a bare `Rejected` verdict in the final column. Some rows mix verdicts or use prose, so these are text counts, not mutually exclusive categories. The Phase 2 brief requires at least five rejected/fixed suggestions; the log's 35 `Fixed` rows exceed that threshold. The final-report and PDF-repair prompts were added during this assembly and are included in these counts.

### 7.2 Where AI helped

- **Requirements and diagrams:** AI converted the brief into user stories, acceptance criteria and PlantUML/Mermaid drafts, which the team corrected against section 2.5 states and FR/NFR IDs.
- **Code and refactoring:** AI drafted the adapter/factory boundary, ordered-fraud-chain design, event/Observer wiring, notification retry loop, signed callback receiver and frontend components. The team then compiled, tested and corrected the output.
- **DevOps:** AI generated Dockerfile/Compose and GitHub Actions drafts; the final CI uses path filters, health waits, mock contract tests, rollback rehearsals and two-command local startup.
- **Documentation:** AI produced ADR options, pattern notes, prompt-log entries and this report's structure; ADR-001–005 record the alternatives and consequences rather than only the final choice.
- **Traceability:** AI helped keep requirement IDs, hard cases and task IDs in the tracker, making it possible to distinguish merged evidence from open work.

### 7.3 Where AI failed or needed correction

| Example | First AI output | Human correction / lesson |
|---|---|---|
| Payment State pattern | A full class-per-state Spring hierarchy. | Rejected as over-engineering; kept a pure Java transition table centralising section 2.5 rules. |
| Fraud Chain of Responsibility | Manual `next` references inside each rule. | Replaced with an ordered Spring bean list; rules stay independent and order is explicit. |
| Callback/retry design | Early answers treated all biller failures as refundable or lost callback context. | Corrected to query-only `Unknown` retries, retained holds, provider persistence on accepted/timeout results, and idempotent event IDs. |
| Event broker | A design where side effects could be published before commit or block payment on broker failure. | Publish after commit, contain broker failures, make consumers idempotent, and reconcile from the database. ADR-004 records RabbitMQ vs Kafka vs outbox. |
| Admin authorization | Suggestions that implied real security from client-supplied headers. | ADR-005 states header roles are trusted for demo role checks only; production would use JWT/OIDC. |
| Frontend accessibility | Main CI #50195279339 failed the Firefox accessibility check during sidebar animation. | PR #54 changed wordmark semantics and waited for animation before checking contrast; this was a real CI failure, not a theoretical concern. |
| Deployment verification | A Dokploy configuration reported success but public routing returned 404. | The prompt log records it as unverified; the report does not claim external provider or public-URL success. |
| Report PDF rendering | The first Markdown-to-PDF render failed with nested `<font>`/`<b>` tags because code spans containing `**` were converted after bold markup. | Inline code was stashed before bold conversion, then the PDF was re-rendered and checked for page count and out-of-bounds text. This is one of the 35 `Fixed` prompt-log rows. |

The consistent lesson is that AI is fast at producing plausible structure but weak at project-specific invariants: section 2.5 legality, money exactness, ledger-derived balances, idempotency, trust boundaries and what evidence actually proves. Every PR had to be reviewed, compiled and tested; the brief's rule about understanding every committed line was applied.

---

## 8. Current gaps and acceptance honesty

The following remain explicitly open in the 2026-12-18 tracker and are **not** reported as complete:

- `FR-27` refunds: support review/approval API (`UY-REF-01`), payment-side linked requests (`J-REF-01`) and wallet ledger credit (`R-REF-01`) remain incomplete.
- `U-PERF-01`: sustained 100 payments/second for one minute has not been measured.
- `U-CLEAN-01`: independent clean-clone/two-command acceptance run by someone other than the author is not evidenced.
- `J-TDD-01` and `R-TDD-01`: payment-state and ledger-balance TDD sequences are not evidenced.
- Shared test slices (`U-TEST-01`) need independent wallet/payment acceptance sign-off even though cross-module tests exist.
- Team ratification of the TopUpNet callback mock contract and `X-Actor-*` header convention remains open; ADR-005 records acceptance of the convention but not real authentication.
- External biller provider behaviour is outside the mock contracts; ElectroCo v2 field names/signing and TopUpNet callback fields are project mock decisions.

This report is assembled from merged `main` evidence through `55fd2ff` and the repository documents listed above. It avoids treating branch-only or PR-only work as delivered, and it records CI failures and unverified deployment results rather than hiding them.

---

## Appendix A — Evidence map

| Report section | Primary repository evidence |
|---|---|
| Architecture | `docs/adr/ADR-001-architecture-style.md`, `ADR-002-module-communication.md`, `ADR-003-data-ownership.md`, `ADR-004-event-broker.md`, `ADR-005-support-admin-authorization.md`, `docs/design/architecture/B1-architecture.md`, `src/main/java/com/paylink/` |
| Patterns | `docs/design/patterns/*`, `docs/design/patterns/pattern-to-folder-map.md`, `docs/report/andrew-phase-2-contribution.md` |
| Tests and coverage | `src/test/java/`, `pom.xml`, `docs/testing/*`, `Project Context/PayLink_Phase2_Member_Checklists_and_Final_Acceptance.md`, CI runs #50065002100, #50195279339, #50198381191 |
| Pipeline | `.github/workflows/ci.yml`, `docker-compose.yml`, `docker-compose.dokploy.yml`, `scripts/`, `README.md` |
| AI lessons | `docs/prompt-log.md`, `docs/design/patterns/*`, `docs/adr/*`, tracker decisions |
| Assignment criteria | `Project Context/PayLink Year Work Project - Student Brief.md`, section 5 (AI) and section 7 (rules) |
