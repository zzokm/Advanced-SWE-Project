# PayLink Phase 2 Member Checklists and Final Acceptance

This is the member-by-member working checklist. It repeats the stable task IDs so members can use them in issues, pull requests and reports. The [canonical task register](PayLink_Phase2_Task_Register_and_Dependency_Map.md) contains full deliverable definitions and is the only dependency map. This checklist keeps the detailed member task text and statuses; blocker relationships live only in the register.

**Status snapshot:** 2026-12-13 (Africa/Cairo). `origin/main` is `d6d00ba` ([PR #21](https://github.com/zzokm/Advanced-SWE-Project/pull/21) merged). [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16) is rebased on main at `b59fecf`; its CI passed, but the changes-requested review is still open. [PR #22](https://github.com/zzokm/Advanced-SWE-Project/pull/22) is stacked on #16 at `96df8a6`, CI #49154584997 passed. [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) is open on #22 at `333fc71`, CI #49156869178 passed. PR work remains pending merge. Four ElectroCo mock tests pass. Local Maven verification cannot resolve Maven Central's Testcontainers BOM because Java rejects the certificate; CI supplied Java validation. See the register for the latest task-level evidence and owners.

## Keeping this checklist current

AI assistants used to implement or document project work must update this checklist and the [canonical task register](PayLink_Phase2_Task_Register_and_Dependency_Map.md) before completing work that changes a deliverable, its owner, status, evidence, dependency or acceptance criterion.

- Keep each member’s full task details and evidence notes in this checklist. Keep the full task definitions, owners and every direct **Blocked by** / **Blocks** relationship in the canonical register only.
- Do not repeat blocker explanations or dependency lists here. When a checklist entry needs to point to a dependency, name the exact task ID and direct the reader to the register.
- Keep IDs and statuses consistent between both files; check that every register task appears in the appropriate member, shared or unassigned section.
- For every complete `[x]` or partial `[~]` task, put linked PR number(s) immediately before the task ID using `[PR #N](https://github.com/zzokm/Advanced-SWE-Project/pull/N) **TASK-ID**`. Link every number, use the PRs that support the current status, and include multiple links when evidence spans PRs.
- `[x]` means complete on merged `main`; `[~]` means partial or pending review/merge; `[ ]` means incomplete or not evidenced. Never describe unmerged PR work as complete.
- Refresh the status snapshot only after checking the repository and relevant PR/CI state; record the branch/head, review and CI evidence accurately.
- Update affected member, shared/unassigned and final-acceptance sections. Preserve requirement IDs and hard-case criteria; do not invent scope or silently change ownership.
- Keep schedule dates and deadlines out of this tracker; the snapshot date is status metadata only.
- Log meaningful AI-assisted edits in `docs/prompt-log.md` using the brief’s table format.

## Status and task-ID key

- `[x]` = evidenced as complete in merged work on `main`.
- `[~]` = partial, in an open PR, or waiting on review/decision.
- `[ ]` = incomplete or not evidenced.
- IDs use **R** (Roaa), **J** (Joy), **Y** (Yehia), **A** (Andrew), and **U** (unassigned at origin). An adopted U task keeps its U ID; the current owner is shown separately in the canonical register.
- Task descriptions below use the same IDs as the [canonical task register](PayLink_Phase2_Task_Register_and_Dependency_Map.md); full dependency relationships are maintained there only.

## Shared decisions and gates

- [ ] **U-DEC-01 — ElectroCo v2 contract.** Approve changed wire fields, pounds-to-piasters representation/rounding, signing canonicalization and key configuration.
- [ ] **U-DEC-02 — TopUpNet callback contract.** Approve payload, signature/authentication, validation and duplicate identifier.
- [ ] **U-DEC-03 — FR-27 refund policy and owner.** Decide completed-payment refund scope and approval flow against the brief's final `Completed` state.
- [~] [PR #19](https://github.com/zzokm/Advanced-SWE-Project/pull/19) **U-DEC-04 — Admin authorization/audit identity.** Andrew's ADR-005 proposes role headers and is pending team review; trusted headers enforce roles but are not caller authentication.

## Roaa — Accounts & Wallet; Fees & Commissions

Owns customers, verification, wallet, ledger, holds, top-ups, refund wallet work, fees and commissions. Requirements include FR-1–5, FR-16 and FR-17. Pattern: Strategy. TDD feature: ledger balance. Wallet hard case: #4.

- [x] [PR #11](https://github.com/zzokm/Advanced-SWE-Project/pull/11) [PR #14](https://github.com/zzokm/Advanced-SWE-Project/pull/14) **R-WAL-01 — Registration, verification, wallet/ledger persistence and balance API (FR-1–5).** Present in merged [PR #14](https://github.com/zzokm/Advanced-SWE-Project/pull/14) and related merged account work.
- [x] [PR #14](https://github.com/zzokm/Advanced-SWE-Project/pull/14) **R-WAL-02 — Wallet contract and ledger-derived balance:** `getBalances`, `credit`, `hold`, `release`, `charge`; exact decimal money and idempotent transaction references. Merged in [PR #14](https://github.com/zzokm/Advanced-SWE-Project/pull/14).
- [x] [PR #14](https://github.com/zzokm/Advanced-SWE-Project/pull/14) **R-WAL-03 — Top-up and wallet transaction history (FR-3, FR-4).** Merged in [PR #14](https://github.com/zzokm/Advanced-SWE-Project/pull/14).
- [ ] **R-WAL-04 — Wallet concurrency and hard case #4.** Test concurrent spending cannot produce a negative available balance.
- [x] [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13) **R-FEE-01 — Fixed, percentage, tiered and promotional fee strategies/configuration (FR-16).** Merged in [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13).
- [~] [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13) **R-FEE-02 — 40% agent commission after completed payment only (FR-17).** Calculator/service is merged; the completion trigger and exactly-once integration are not evidenced.
- [ ] **R-REF-01 — Wallet side of approved completed-payment refund (FR-27).**
- [ ] **R-TDD-01 — Ledger-balance TDD evidence.** Show failing test → implementation → cleanup in history.
- [ ] **R-STR-01 — Strategy pattern note.** Include problem, before-code, AI prompt/answer, critique, final code and folder map.
- [ ] **R-INT-01 — Wallet API/database integration evidence.**
- [ ] **U-DEP-01 — Deployment, health check and tested rollback.** Assigned to Roaa in the team plan.


## Joy — Payment Processing; Fraud Checks

Owns inquiry/pay orchestration, payment lifecycle, idempotency, retries and fraud. Requirements include FR-8–13, FR-18 and FR-19. Patterns: State and Chain of Responsibility. TDD feature: payment state machine. Hard cases: #1 and #2.

- [x] [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13) [PR #21](https://github.com/zzokm/Advanced-SWE-Project/pull/21) **J-PAY-01 — Inquiry/payment persistence, idempotency, state machine, hold/charge/release, limits and fraud (FR-8–13, FR-18–19).** Baseline merged in [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13); bill-amount-only fix merged in [PR #21](https://github.com/zzokm/Advanced-SWE-Project/pull/21) (`d6d00ba`).
- [~] [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13) [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) **J-PAY-02 — Unknown status-query retries after 1/5/15 minutes (FR-13; hard case #2).** Scheduler is merged, but still resubmits via `submitPayment`. [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) exposes timed `queryStatus`; Joy's retry worker must use it.
- [ ] **J-CB-01 — Idempotent payment-state update operation for TopUpNet callback (FR-14; hard case #6).**
- [ ] **J-REF-01 — Payment side of approved completed-payment refund.** Keep `Completed` final.
- [ ] **J-INT-01 — Payment API/database integration journey/tests.**
- [~] [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13) **J-OPENAPI-01 — OpenAPI for at least 20 REST endpoints.** Springdoc/current endpoints exist; full inventory and threshold are unverified.
- [ ] **J-TDD-01 — Payment-state TDD evidence.** Show failing test → implementation → cleanup.
- [x] [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13) **J-PAT-01 — State and Chain of Responsibility pattern notes.** Merged in [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13).


## Yehia — Biller Catalog and Biller Integration

Owns catalog, adapters, three mock billers and TopUpNet callback integration. Requirements include FR-6, FR-7 and FR-14–15. Pattern: Adapter and Factory. TDD feature: ElectroCo adapter/timeout. Hard cases: #3, #6 and #8.

- [~] [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) **Y-CAT-01 — Active biller list with biller/service UUIDs and required fields (FR-7).** Existing list is merged; [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) adds IDs and tests, CI passed but it is unmerged.
- [x] [PR #15](https://github.com/zzokm/Advanced-SWE-Project/pull/15) **Y-PAT-01 — Adapter/Factory pattern note.** Merged in [PR #15](https://github.com/zzokm/Advanced-SWE-Project/pull/15); bridge status and limits are refreshed in [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23).
- [~] [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16) **Y-ADM-01 — Admin add/edit/enable/disable billers, services and input fields with reason audit (FR-6).** Implemented with API tests in [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16); CI passed, changes-requested review remains. `X-Admin-Id` is attribution, not authentication.
- [~] [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16) **Y-INT-01 — Catalog admin API/database evidence.** PostgreSQL Testcontainers test is in [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16); CI passed. Full journey ownership/evidence remains under U-TEST-01.
- [~] [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) **Y-BRIDGE-01 — Connect catalog IDs to gateway factory and inquiry/pay/status; validate and persist customer input.** Implemented in [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) at `333fc71`; CI #49156869178 passed, but PR is unmerged.
- [~] [PR #12](https://github.com/zzokm/Advanced-SWE-Project/pull/12) [PR #22](https://github.com/zzokm/Advanced-SWE-Project/pull/22) **Y-ELE-01 — ElectroCo v1 adapter/timeout/mock and settlement export.** Adapter/mock merged in [PR #12](https://github.com/zzokm/Advanced-SWE-Project/pull/12); settlement CSV endpoint is in [PR #22](https://github.com/zzokm/Advanced-SWE-Project/pull/22), CI passed but awaits merge/review.
- [~] [PR #22](https://github.com/zzokm/Advanced-SWE-Project/pull/22) **Y-SETTLE-01 — Daily settlement CSV endpoint and configurable discrepancy rows (FR-26 demo).** ElectroCo endpoint and four Python tests are in [PR #22](https://github.com/zzokm/Advanced-SWE-Project/pull/22) at `96df8a6`; CI #49154584997 passed.
- [~] [PR #22](https://github.com/zzokm/Advanced-SWE-Project/pull/22) [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) **Y-FAIL-01 — Resolve biller name by UUID and normalize provider errors to stable customer-safe codes (FR-22).** Initial lookup/taxonomy/ElectroCo mapping are in [PR #22](https://github.com/zzokm/Advanced-SWE-Project/pull/22); Payment API/persistence propagation is in [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23). Both PRs are unmerged; Andrew review of the code set and other adapters' mappings remain.
- [ ] **Y-AQUA-01 — AquaCo XML adapter/mock, known errors/refusal and 2–4 second response (hard case #3).** An internal proposal exists, but is not approved.
- [ ] **Y-TOP-01 — TopUpNet initial request/accepted-response adapter.**
- [ ] **Y-CB-01 — TopUpNet async adapter/mock and authenticated, duplicate-safe callback (FR-14; hard case #6).**
- [ ] **Y-ELE-02 — ElectroCo v2 changed fields, piaster conversion and request signing; report exact changed files.**
- [ ] **Y-RES-01 — Demonstrate one unavailable biller does not interrupt another's flow.**
- [ ] **Y-JOURNEY-01 — Register → top-up → inquiry → pay with ElectroCo, API/database evidence.**
- [ ] **Y-TDD-01 — ElectroCo adapter/timeout TDD evidence.** Verify red/green/cleanup history for [PR #12](https://github.com/zzokm/Advanced-SWE-Project/pull/12); not established by current evidence.


## Andrew — Events, Notifications, Reconciliation, Audit and Support/Admin

Owns notifications, reconciliation, audit, support/admin endpoints, config and broker. Requirements include FR-20–26 and FR-28. Pattern: Observer. TDD feature: notification retry. Hard cases: #5 and #7.

- [~] [PR #19](https://github.com/zzokm/Advanced-SWE-Project/pull/19) **A-EVT-01 — Event names/payloads and lifecycle event publication.** Event contract/ADR-004 are recorded in merged [PR #19](https://github.com/zzokm/Advanced-SWE-Project/pull/19); payment publishers and consumers are not implemented.
- [ ] **A-NOT-01 — SMS/email/push stubs, templates, retry and undelivered status (FR-22/23; hard case #5).**
- [~] [PR #20](https://github.com/zzokm/Advanced-SWE-Project/pull/20) **A-BROKER-01 — RabbitMQ in Compose and Notification/Reconciliation consumption.** RabbitMQ container/health check merged in [PR #20](https://github.com/zzokm/Advanced-SWE-Project/pull/20); publishers/consumers, bounded retries and dead-letter handling remain.
- [~] [PR #14](https://github.com/zzokm/Advanced-SWE-Project/pull/14) [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16) **A-AUD-01 — Audit every money movement/admin action with actor, time and reason (FR-25).** Ledger and catalog admin audit records exist in separate modules; end-to-end 100% completeness and role enforcement are not evidenced.
- [ ] **A-CB-01 — Callback duplicate audit/event convention.**
- [ ] **A-SUP-01 — Support payment search/history, block/unblock, runtime fee/limit config and daily totals (FR-20/21/24/28).**
- [~] [PR #18](https://github.com/zzokm/Advanced-SWE-Project/pull/18) [PR #22](https://github.com/zzokm/Advanced-SWE-Project/pull/22) **A-REC-01 — Nightly settlement reconciliation and discrepancy report (FR-26; hard case #7).** CSV contract is merged in [PR #18](https://github.com/zzokm/Advanced-SWE-Project/pull/18); ElectroCo mock endpoint is in [PR #22](https://github.com/zzokm/Advanced-SWE-Project/pull/22); worker/report are not evidenced.
- [ ] **A-INT-01 — API/database evidence for events, audit and reconciliation.**
- [ ] **A-TDD-01 — Notification retry TDD evidence and Observer note/map.**


## Unassigned or missing ownership

- [ ] **U-DEC-01 — ElectroCo v2 contract decision.** Team/instructor must settle the omitted field/signing rules.
- [ ] **U-DEC-02 — TopUpNet callback contract decision.** Team/Joy/Andrew must approve payload, auth, validation and duplicate identifier.
- [ ] **U-DEC-03 — FR-27 scope and ownership.** Team/instructor must reconcile requested completed-payment refund with final `Completed` state.
- [~] [PR #19](https://github.com/zzokm/Advanced-SWE-Project/pull/19) **U-DEC-04 — Admin authorization/audit identity decision.** Andrew has an ADR proposal; team review is pending.
- [~] [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16) **U-TEST-01 — Assign cross-module API/database test owner and environment.** Yehia's catalog Testcontainers test is in [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16); the full journey owner remains unassigned.
- [ ] **U-INT-01 — In-container full API/database acceptance journey.** Owner unassigned unless team assigns it.
- [ ] **U-FE-01 — Simple web frontend (not CLI).** Owner unassigned.
- [ ] **U-PERF-01 — Sustained 100 payments/sec measurement.** Owner unassigned.
- [ ] **U-CI-01 — >70% domain coverage threshold/report.** Owner unassigned.
- [ ] **U-CLEAN-01 — Independent clean-clone/two-command acceptance run.** Must be performed by someone other than the author; owner not assigned.
- [ ] **U-REPORT-01 — Assemble final report/demo/tag/upload.** Joy owns PDF assembly; remaining coordination owner needs confirmation.
- [x] **Schema baseline — at least 10 tables and checked-in migrations.** `V1__init_schema.sql`, V103 and V110 are on main; current baseline has 12 tables. No U task ID was assigned for this deliverable in the register.
- [ ] **OpenAPI inventory — minimum 20 endpoints.** Tracked by J-OPENAPI-01.
- [ ] **NetCo batch scope.** Optional under FR-15; team should record whether it is excluded.
- [ ] **Discussion preparation.** Each member must understand and explain their own work. This is an individual responsibility, not a substitute for implementation evidence.

## Final Phase 2 delivery checklist

The checkboxes below are overall acceptance gates. Their task IDs identify the contributing work; review the task register for dependency relationships. Final acceptance requires evidence on merged `main` and the tagged delivery, not only in open PRs.

### Working product and requirements

- [ ] Deliver Accounts/Wallet, Biller Catalog/Integration, Payment/Fraud, Fees/Commissions, Notifications and Reconciliation with persistence. **IDs:** R-WAL-01–04, R-FEE-01/02, Y-CAT-01/Y-ADM-01/Y-BRIDGE-01, J-PAY-01/02, A-NOT-01/A-REC-01.
- [ ] Demonstrate registration → top-up → inquiry → pay through ElectroCo and a known failure that releases held funds correctly. **IDs:** R-WAL-01–03, J-PAY-01/02, Y-JOURNEY-01/Y-ELE-01, U-TEST-01.
- [ ] Demonstrate three billers: ElectroCo, AquaCo, TopUpNet; NetCo batch is optional. **IDs:** Y-ELE-01, Y-AQUA-01, Y-TOP-01, Y-CB-01.
- [ ] Implement FR-1–FR-26; make and document a team decision on Could items FR-27/FR-28. **IDs:** member task IDs above, U-DEC-03, A-SUP-01.
- [ ] Keep money exact, ledger-derived and idempotent; enforce payment state rules and never release funds while Unknown. **IDs:** R-WAL-02, J-PAY-01/02.
- [ ] Configure section 2.6 fees, limits, commission, velocity, timeout, retries and rounding. **IDs:** R-FEE-01/02, J-PAY-01/02.
- [ ] Document at least 20 REST endpoints in OpenAPI and deliver one asynchronous flow. **IDs:** J-OPENAPI-01, Y-CB-01, A-EVT-01/A-BROKER-01.
- [ ] Deliver the simple web frontend. **ID:** U-FE-01.

### Architecture, database and integration

- [ ] Show module/package boundaries, public interfaces, tests and declared layered/hexagonal architecture. **IDs:** Y-PAT-01, J-PAT-01, A-TDD-01 and each module's implementation tasks.
- [x] Have at least 10 relational tables with checked-in migrations; current main has 12.
- [x] Provide three ADRs for architecture style, module communication and data ownership; they exist on main. **Follow-up:** review ADR-004/005 acceptance with the team.
- [ ] Include a one-page performance, availability and modifiability analysis. **ID:** U-REPORT-01.
- [ ] Run Notifications and Reconciliation through the chosen broker/event split in Compose. **IDs:** A-EVT-01, A-BROKER-01, A-NOT-01, A-REC-01.
- [ ] Complete ElectroCo v2 in integration/config only and report exact changed files. **IDs:** U-DEC-01, Y-ELE-02.
- [ ] Provide a Compose stack with application, database, broker and all required mock billers. **IDs:** A-BROKER-01, Y-ELE-01, Y-AQUA-01, Y-TOP-01.

### Tests, quality and CI/CD

- [ ] Show TDD red/green/cleanup for ledger balance, payment state machine and ElectroCo adapter/timeout; include notification retry where available. **IDs:** R-TDD-01, J-TDD-01, Y-TDD-01, A-TDD-01.
- [ ] Pass automated hard-case tests #1–#8: duplicate request; timeout→Unknown; AquaCo refusal/release/notification; wallet concurrency; notification provider failure; duplicate TopUpNet callback; reconciliation discrepancy; add biller without core changes. **IDs:** J-PAY-01/02, Y-AQUA-01/Y-CB-01/Y-ADM-01, R-WAL-04, A-NOT-01/A-REC-01.
- [ ] Pass unit and API/database integration tests from a clean environment. **IDs:** U-TEST-01, U-INT-01, R-INT-01, Y-INT-01, J-INT-01, A-INT-01.
- [ ] Build, lint, test, publish image builds and report >70% domain coverage on every push. **ID:** U-CI-01; every member contributes domain tests.
- [ ] Deploy locally on main, health-check and rehearse rollback. **ID:** U-DEP-01.
- [ ] Demonstrate outage isolation and 100 payments/sec for one minute. **IDs:** Y-RES-01, U-PERF-01.
- [ ] Main is green at handoff; final tag points to reviewed delivery snapshot. **IDs:** U-REPORT-01, U-CLEAN-01.

### Patterns and written evidence

- [ ] Demonstrate five patterns with real code: Strategy, State, Chain of Responsibility, Adapter, Factory and Observer (at least five distinct). **IDs:** R-STR-01, J-PAT-01, Y-PAT-01, A-TDD-01.
- [ ] Each pattern note includes problem, before-code, AI prompt/answer, critique and final code; map patterns to folders.
- [ ] Keep `/docs/prompt-log.md` honest and complete; include rejected/fixed suggestions and report references.
- [ ] README must let a clean clone run with two commands and include a sample journey. **ID:** U-CLEAN-01.
- [ ] Include local-vs-two-cloud deployment comparison; report ≤15 pages; record eight-minute demo and final upload readiness. **ID:** U-REPORT-01.

## Final acceptance criteria

The delivery is acceptable only when every mandatory checkbox above has evidence in the tagged repository/report and no required feature is represented solely by an unmerged PR or undocumented chat decision. A clean-clone reviewer must be able to run the documented commands, start the complete stack, register/top-up/inquire/pay with mock billers, observe safe known-failure handling, inspect OpenAPI and audit records, and see all eight hard-case tests, >70% domain coverage, image builds and deployment health/rollback evidence. The report/demo must explain architecture, patterns, ElectroCo v2 isolation, performance/availability, deployment comparison and AI-use critique.
