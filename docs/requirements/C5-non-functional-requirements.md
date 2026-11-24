# C5 - Non-Functional Requirements (NFRs)

- **Deliverable:** Phase 1 Requirements Pack
- **Owner:** Member C (Yehia Elzokm - Quality & DevOps Lead)
- **Status:** Complete - ready for team review and integration into `requirements.md`
- **Traceability:** Student Brief Section 3.3 & Section 2.7

---

## 1. Overview & Quality Strategy

Non-functional requirements (NFRs) define the operational quality, constraints, and resilience guarantees of PayLink. In accordance with Section 3.3 of the PayLink Student Brief, each requirement below specifies:
1. A **measurable target metric**.
2. The **underlying business rationale**.
3. A concrete **measurement & verification method** (to be executed via automated tests and CI/CD pipelines in Phase 1 and Phase 2).

---

## 2. Measurable Non-Functional Requirements

### NFR-1: Financial Correctness & Ledger Invariant
- **Quality Attribute:** Correctness / Data Integrity
- **Target:** **Zero double charges** and **zero negative balances** under concurrent load and duplicate request attempts.
- **Specification:**
  - Balances are strictly derived as the sum of append-only `ledger_entries`; direct balance field mutation is strictly prohibited.
  - The held balance must never exceed available balance.
  - Concurrent requests on the same wallet must be isolated via transactional locks (optimistic or pessimistic database row locking).
  - Repeated requests carrying the same `idempotency_key` must return identical responses without creating additional ledger movements.
- **Measurement Method:**
  - Automated concurrency stress test suite using multi-threaded integration tests (`CompletableFuture` / JUnit 5 concurrent executor) simulating 50 concurrent transactions hitting a single wallet simultaneously.
  - Database assertions verifying:
    $$\text{COUNT}(\text{double charges}) = 0$$
    $$\forall w \in \text{Wallets}, \quad \text{Balance}(w) \ge 0$$
    $$\text{Sum}(\text{LedgerEntries}) = \text{Balance}(w)$$

---

### NFR-2: Sustained Throughput & Response Latency
- **Quality Attribute:** Performance / Scalability
- **Target:** **100 payments per second sustained for 1 minute** against mock billers, with **95% of inquiry/payment requests completing under 1,000 ms** (excluding external biller timeouts).
- **Specification:**
  - The system must handle peak bill-payment windows without thread starvation or database connection pool exhaustion.
  - Asynchronous workflows (event publishing, notification dispatch) must not block the core payment execution thread.
- **Measurement Method:**
  - Executed via an automated load-testing tool (k6 or Apache JMeter) in the CI environment or local staging runner against the containerized application and mock biller servers.
  - Pass criteria:
    - Sustained request rate $\ge 100\text{ req/s}$ for 60 seconds.
    - Error rate $< 0.1\%$ (excluding expected client-side 4xx rejections).
    - p95 latency $\le 1,000\text{ ms}$.

---

### NFR-3: Biller Fault Isolation & Outage Resilience
- **Quality Attribute:** Resilience / Availability
- **Target:** **100% isolation of biller failures.** A complete outage, slowdown, or malformed response from one biller (e.g., AquaCo or ElectroCo) must never degrade or prevent payments to other functioning billers.
- **Specification:**
  - Individual biller integrations must operate behind circuit breakers and strict client timeouts (maximum 10 seconds for live billers before transitioning to `Unknown`).
  - Thread pools or connection budgets must be partitioned per biller adapter to prevent cascading failures.
- **Measurement Method:**
  - Chaos/fault-injection test: Mock AquaCo is configured to drop connections or delay responses by 15 seconds. Simultaneously, 20 payments are issued to ElectroCo.
  - ElectroCo payment success rate must remain at $100\%$, and AquaCo payments must transition cleanly to `Unknown` exactly at the 10-second mark without exhausting server worker threads.

---

### NFR-4: Architectural Modifiability & Extension Isolation
- **Quality Attribute:** Modifiability / Maintainability
- **Target:** Adding a brand-new biller integration must touch **only the Biller Integration module and configuration files**; zero modifications to Accounts, Wallet, Fees, Fraud, or Payment Processing domain logic.
- **Specification:**
  - Biller integration must adhere to the **Adapter Pattern** and **Factory Pattern**.
  - All biller adapters must implement the standardized `BillerGatewayPort` contract without leaking protocol specifics (REST, SOAP, batch CSV).
- **Measurement Method:**
  - Git diff analysis during Phase 2 Change Request / Biller Addition evaluation:
    $$\Delta \text{ files outside } (\texttt{biller-integration/} \cup \texttt{config/}) = 0$$
  - Automated architectural fitness function (using ArchUnit in Java or dependency-cruiser) asserting that core domain modules do not depend on concrete biller adapter implementations.

---

### NFR-5: End-to-End Auditability & Traceability
- **Quality Attribute:** Auditability / Compliance
- **Target:** **100% of money movements and administrative actions must generate an immutable audit record** containing `actor_id`, `actor_type`, `action`, `entity_id`, `entity_type`, `timestamp`, and `reason`.
- **Specification:**
  - Audit logging must occur within the same database transaction boundary as ledger writes, or guaranteed via transactional outbox / domain events.
  - Logs must be append-only and tamper-evident.
- **Measurement Method:**
  - Automated integration test suite validating that every initiated top-up, payment hold, payment capture, fee deduction, commission credit, refund, and admin limit/fee update produces exactly one corresponding `audit_log` row.
  - Verification formula:
    $$\frac{\text{Audit Records}}{\text{Auditable Domain Events}} = 1.00 \quad (100\%)$$

---

### NFR-6: Test Coverage on Domain Logic
- **Quality Attribute:** Testability / Reliability
- **Target:** **Minimum 70% line coverage** and **minimum 60% branch coverage** on core domain logic (`application/` and `domain/` packages), measured and reported automatically in CI.
- **Specification:**
  - Core payment state machine, fee calculation strategies, fraud rule chains, and ledger reconciliation algorithms must be thoroughly covered by unit and integration tests.
  - Every hard case (#1 through #8 in Section 2.7) must correspond to at least one dedicated automated test.
- **Measurement Method:**
  - JaCoCo code coverage plugin configured in Maven/Gradle and enforced via the GitHub Actions CI pipeline (`ci.yml`).
  - Pull requests failing the 70% domain coverage threshold are automatically blocked from merging.

---

## 3. Summary Matrix

| ID | Quality Attribute | Metric Target | Verification Method | Enforcement Stage |
|---|---|---|---|---|
| **NFR-1** | Correctness | 0 double charges, 0 negative balances | Multi-threaded concurrency integration test | CI Test Suite |
| **NFR-2** | Performance | 100 req/s sustained for 1 min, p95 $\le 1000\text{ ms}$ | Automated k6 / JMeter load script | CI / Staging Run |
| **NFR-3** | Resilience | Biller failure impact = 0 on other billers | Fault-injection integration test | CI Test Suite |
| **NFR-4** | Modifiability | 0 core domain file modifications on new biller | ArchUnit test & Git diff analysis | PR Review & Build |
| **NFR-5** | Auditability | 100% financial & admin events audited | Transactional audit verification test | CI Test Suite |
| **NFR-6** | Testability | $\ge 70\%$ domain line coverage | JaCoCo coverage check in GitHub Actions | PR Gate |
