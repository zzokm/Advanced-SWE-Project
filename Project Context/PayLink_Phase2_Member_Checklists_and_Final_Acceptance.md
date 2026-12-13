# PayLink Phase 2 Work and Final Delivery Checklist

**Status snapshot:** 2026-12-13 (Africa/Cairo). Repository checked at `origin/main` merge `d6d00ba` (PR #21 merged). PR #16 is rebased on this main at `b59fecf`; CI runs #49149772729 and #49149768445 passed, but review is changes-requested and merge is pending. PR #22 is a draft stacked on #16 at `96df8a6`; CI run #49154584997 passed after the settlement-order fix (earlier head `fdcb4a8` runs #49151027269 and #49150983116 passed). PR #23 is a draft stacked on #22 at `e019575`; its first CI run #49155094188 found an outdated seven-argument `PaymentResult` constructor in a test, fixed with a compatibility overload. Runs #49155406377, #49155600038 and #49156260568 passed all stages, including Compose health. Python settlement tests pass (4/4); Maven cannot resolve the Testcontainers BOM locally because Java rejects the Maven Central certificate. See the task register for task-level evidence, dependencies, and owners.

## Numbered task register

The canonical per-member task checklist, stable IDs, current owners, and explicit “Blocked by” / “Blocks” dependencies are in [`docs/phase2-task-register.md`](../docs/phase2-task-register.md). IDs use R (Roaa), J (Joy), Y (Yehia), A (Andrew), and U (unassigned at origin). Work adopted from the unassigned list keeps its original U-ID; its current owner is shown separately. Every task row has a status and dependency links.

Contract proposals and unresolved product decisions are tracked in [`docs/biller-contract-proposals.md`](../docs/biller-contract-proposals.md). They are proposals, not settled team or instructor decisions.

## Status rules

- `[x]` means evidenced in the inspected repository or merged PR; it does not by itself prove every acceptance criterion.
- `[~]` means partial, pending review, or blocked on a named decision/dependency.
- `[ ]` means incomplete or not evidenced.
- Changes in unmerged PRs are pending; only merged work is described as on `main`.
- Every task row in the canonical register lists what blocks it and what it blocks. Use the brief as authority if a tracker statement conflicts with it.

## Final Phase 2 delivery checklist

### Working product and requirements

- [ ] Implement all required modules: Accounts/Wallet, Biller Catalog, Payment Processing, Biller Integration, Fees/Commissions and Notifications, with database persistence.
- [ ] Demonstrate a complete registration → top-up → inquiry → pay journey through ElectroCo, plus a known failure path that releases held funds correctly.
- [ ] Support at least three distinct mock billers (ElectroCo, AquaCo, TopUpNet); NetCo batch is optional.
- [ ] Implement required FR-1–FR-26; make and document a conscious decision on Could items FR-27 and FR-28, implementing FR-28 if the team scope/ownership plan retains it.
- [ ] Keep money exact (`BigDecimal`, never floating point), ledger-derived, and idempotent. Preserve payment state rules and never release funds while an outcome is Unknown.
- [ ] Put the section 2.6 fees, limits, commission, velocity, timeout, retries and rounding values in configuration as required.
- [ ] Provide at least 20 REST endpoints documented with OpenAPI and one asynchronous flow.
- [ ] Provide a simple web frontend. The team selected a frontend rather than a CLI client; keep it focused on demonstrating the backend flows.

### Architecture, database, and integration change

- [ ] Modular monolith follows the declared layered or hexagonal architecture; each module has a package/service boundary, public interface and tests.
- [ ] Relational schema contains at least 10 tables with checked-in migrations.
- [ ] At least three ADRs in `/docs/adr/`: architecture style, module communication and data ownership; each compares at least two alternatives and their trade-offs.
- [ ] Include a one-page analysis of performance, availability and modifiability for the chosen architecture.
- [ ] Notifications and Reconciliation use a broker/event bus or equivalent service split and run in Docker Compose.
- [ ] ElectroCo v2 works with changed field names, piaster amounts and signed requests; the report names exactly the changed files and demonstrates that other modules did not change.
- [ ] Include one mock/container Dockerfile per runnable component and a Compose stack with application, database and mock billers (plus broker/services used by the final architecture).

### Tests, quality and CI/CD

- [ ] TDD history for at least three features visibly follows failing test → implementation → cleanup; include evidence for Roaa's ledger balance, Joy's payment state machine and Yehia's ElectroCo adapter/timeout, plus Andrew's notification retry where available.
- [ ] Automated tests cover all eight hard cases: #1 duplicate request; #2 ElectroCo timeout to Unknown; #3 AquaCo refusal and hold release/notification; #4 concurrent wallet spending; #5 notification-provider failure; #6 duplicate TopUpNet callback; #7 reconciliation discrepancy; #8 add a biller without changing other modules.
- [ ] Unit and API/database integration tests pass from a clean environment.
- [ ] CI on every push builds, lints, runs tests, reports domain coverage and builds images; domain logic coverage is above 70% in pipeline output.
- [ ] CI/deployment on `main` deploys the complete stack locally, runs a health check and documents/rehearses rollback.
- [ ] Demonstrate resilience: one biller outage does not interrupt another biller's flow; demonstrate performance at 100 payments/second for one minute.
- [ ] Main branch is green at final handoff; final tag points to the reviewed delivery snapshot.

### Patterns and written evidence

- [ ] Apply at least five patterns for real design problems. The current ownership plan identifies Strategy (fees), State and Chain of Responsibility (payment/fraud), Adapter and Factory (billers), and Observer (notifications); the notes must evidence five distinct patterns and working code.
- [ ] Each pattern note contains the problem, code before, AI refactoring prompt and answer, critique of what was wrong/unnecessary/risky, and final code.
- [ ] Add a table mapping every pattern to repository folders.
- [ ] Maintain `/docs/prompt-log.md` with at least five new Phase 2 entries and at least five rejected/fixed AI suggestions with honest reasons; include prompt-log numbers in the report.
- [ ] README lets a stranger run the system with two commands; include prerequisites and a clear sample journey.
- [ ] Include a one-page deployment comparison of local deployment and two cloud options, comparing cost, scaling and risk.
- [ ] Prepare the final report (15 pages maximum): architecture, pattern catalogue, test/coverage results, pipeline/deployment, and evidence-based lessons about AI.
- [ ] Prepare an eight-minute demo showing bill payment through a mock biller, a failed payment being refunded, and pipeline deployment.
- [ ] Ensure the final repository/tag contains all deliverables and is ready for course upload.

## Final acceptance criteria

The final delivery is acceptable only when all required checklist items above are evidenced in the tagged repository and report; no mandatory item is represented solely by an unmerged PR or an undocumented chat decision. A reviewer starting from a clean clone can follow the two-command README, launch the complete Compose stack, exercise registration/top-up/inquiry/pay with a mock biller, observe a safe failure/refund path, inspect the OpenAPI contract and audit trail, and see passing tests, all eight hard-case tests, greater than 70% domain coverage, image builds and a successful local deployment health check on `main`. The report and demo show the required patterns, architecture evolution, ElectroCo v2 isolation, performance/availability evidence, rollback, deployment comparison and AI-use critique. The final tag, report PDF and demo are present and ready to upload.
