# PayLink Phase 2 Member Checklists and Final Acceptance

This is the member-by-member working checklist. It repeats the stable task IDs so members can use them in issues, pull requests and reports. The [canonical task register](PayLink_Phase2_Task_Register_and_Dependency_Map.md) contains full deliverable definitions and is the only dependency map. This checklist keeps the detailed member task text and statuses; blocker relationships live only in the register.

**Status snapshot:** 2026-12-18 (Africa/Cairo). Main `e0afe5e` includes PR #53. [Main CI #50195279339](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50195279339) failed the Firefox accessibility check during sidebar animation. [PR #54](https://github.com/zzokm/Advanced-SWE-Project/pull/54) fixes the wordmark accessibility and waits for the animation before checking contrast. [PR CI #50198381191](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50198381191) passed backend, frontend, browser/accessibility and Compose/rollback on `1033f45`. The PR remains unmerged; a documentation-only evidence update follows.

## Keeping this checklist current

AI assistants used to implement or document project work must update this checklist and the [canonical task register](PayLink_Phase2_Task_Register_and_Dependency_Map.md) before completing work that changes a deliverable, its owner, status, evidence, dependency or acceptance criterion.

- Keep each member’s full task details and evidence notes in this checklist. Keep the full task definitions, owners and every direct **Blocked by** / **Blocks** relationship in the canonical register only.
- Do not repeat blocker explanations or dependency lists here. When a checklist entry needs to point to a dependency, name the exact task ID and direct the reader to the register.
- Keep IDs and statuses consistent. Adopted tasks append the owner suffix to the original U-ID in member sections, such as UY-INT-01 for original U-INT-01. Keep the canonical register U-ID and cite it when referring to blockers.
- For every complete `[x]` or partial `[~]` task, link relevant PR numbers in the task’s detail/evidence text. Keep those PR links in the description after the task ID; do not put PR links before the ID. Link each PR number and include multiple links when evidence spans PRs.
- `[x]` means complete on merged `main`; `[~]` means partial or pending review/merge; `[ ]` means incomplete or not evidenced. Never describe unmerged PR work as complete.
- Refresh the status snapshot only after checking the repository and relevant PR/CI state; record the branch/head, review and CI evidence accurately.
- Update affected member, shared/unassigned and final-acceptance sections. Preserve requirement IDs and hard-case criteria; do not invent scope or silently change ownership.
- Keep schedule dates and deadlines out of this tracker; the snapshot date is status metadata only.
- Log meaningful AI-assisted edits in `docs/prompt-log.md` using the brief’s table format.

## Status and task-ID key

- `[x]` = evidenced as complete in merged work on `main`.
- `[~]` = partial, in an open PR, or waiting on review/decision.
- `[ ]` = incomplete or not evidenced.
- Member-owned IDs use **R** (Roaa), **J** (Joy), **Y** (Yehia), and **A** (Andrew). Adopted tasks append the owner suffix to the U-ID in this checklist, for example **UJ-TEST-01** maps to register task **U-TEST-01**. The canonical register retains original U-IDs.
- Task descriptions below use the same IDs as the [canonical task register](PayLink_Phase2_Task_Register_and_Dependency_Map.md); full dependency relationships are maintained there only.

## Shared decisions and gates


## Roaa — Accounts & Wallet; Fees & Commissions

Owns customers, verification, wallet, ledger, holds, top-ups, refund wallet work, fees and commissions. Requirements include FR-1–5, FR-16 and FR-17. Pattern: Strategy. TDD feature: ledger balance. Wallet hard case: #4.

- [x] **R-WAL-01 — Registration, verification, wallet/ledger persistence and balance API (FR-1–5).** Registration/wallet setup are in merged [PR #11](https://github.com/zzokm/Advanced-SWE-Project/pull/11) and [PR #14](https://github.com/zzokm/Advanced-SWE-Project/pull/14).
- [x] **R-WAL-02 — Wallet contract and ledger-derived balance:** `getBalances`, `credit`, `hold`, `release`, `charge`; exact decimal money and idempotent transaction references. Merged in [PR #14](https://github.com/zzokm/Advanced-SWE-Project/pull/14).
- [x] **R-WAL-03 — Top-up and wallet transaction history (FR-3, FR-4).** Merged in [PR #14](https://github.com/zzokm/Advanced-SWE-Project/pull/14).
- [x] **R-WAL-04 — Wallet concurrency and hard case #4.** Concurrent hold protection and WalletConcurrencyTest are on main via [PR #28](https://github.com/zzokm/Advanced-SWE-Project/pull/28). [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100) passed.
- [x] **R-FEE-01 — Fixed, percentage, tiered and promotional fee strategies/configuration (FR-16).** Merged in [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13).
- [x] **R-FEE-02 — 40% agent commission after completed payment only (FR-17).** Completion accounting and exactly-once commission wiring are on main via [PR #28](https://github.com/zzokm/Advanced-SWE-Project/pull/28). [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100) passed.
- [ ] **R-REF-01 — Wallet side of approved completed-payment refund (FR-27).** Credit the full charged amount once through the ledger after support approval; test duplicate approval and balances.
- [ ] **R-TDD-01 — Ledger-balance TDD evidence.** Show failing test → implementation → cleanup in history.
- [x] **R-STR-01 — Strategy pattern note.** Strategy note and code map are merged in [PR #28](https://github.com/zzokm/Advanced-SWE-Project/pull/28).
- [~] **R-INT-01 — Wallet API/database integration evidence.** Wallet persistence and concurrency are tested, including WalletConcurrencyTest in [PR #28](https://github.com/zzokm/Advanced-SWE-Project/pull/28). Shared cross-module evidence is in [PR #42](https://github.com/zzokm/Advanced-SWE-Project/pull/42) and [PR #43](https://github.com/zzokm/Advanced-SWE-Project/pull/43). Confirm independent wallet API/database acceptance coverage under U-TEST-01.

- [ ] **UR-CLEAN-01 — Independent clean-clone/two-command acceptance run (original ID U-CLEAN-01).** Roaa leads this check; the runner must be someone other than the author. See U-CLEAN-01 in the task register.
- [~] **UR-CI-01 — Contribute wallet-domain coverage toward the 70% gate (original ID U-CI-01).** Wallet concurrency and ledger tests contribute to the merged JaCoCo gate in PR #42. Main CI passed; wallet-specific coverage contribution has not been separately measured. See the task register.
- [~] **UR-TEST-01 — Wallet API/database test slice under shared ownership (original ID U-TEST-01).** Wallet concurrency and persistence tests are on main via PR #28. Confirm the independent wallet API/database slice under U-TEST-01. See the task register.
- [~] **UR-INT-01 — Wallet slice of complete API/database journey (original ID U-INT-01).** The Compose journey exercises registration, top-up and payment on main. Confirm wallet-specific acceptance coverage under U-INT-01. See the task register.

## Joy — Payment Processing; Fraud Checks

Owns inquiry/pay orchestration, payment lifecycle, idempotency, retries and fraud. Requirements include FR-8–13, FR-18 and FR-19. Patterns: State and Chain of Responsibility. TDD feature: payment state machine. Hard cases: #1 and #2.

- [x] **J-PAY-01 — Inquiry/payment persistence, idempotency, state machine, hold/charge/release, limits and fraud (FR-8–13, FR-18–19).** Baseline merged in [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13); bill-amount-only fix merged in [PR #21](https://github.com/zzokm/Advanced-SWE-Project/pull/21) (`d6d00ba`).
- [x] **J-PAY-02 — Unknown status-query retries after 1/5/15 minutes (FR-13; hard case #2).** Query-only Unknown retries with audit/events and retained holds on timeout are merged in [PR #41](https://github.com/zzokm/Advanced-SWE-Project/pull/41). [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100) passed.
- [x] **J-CB-01 — Idempotent payment-state update operation for TopUpNet callback (FR-14; hard case #6).** Transactional idempotent callback state application is merged in [PR #41](https://github.com/zzokm/Advanced-SWE-Project/pull/41); signed success, failure and duplicate integration tests pass in [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100).
- [ ] **J-REF-01 — Payment-side refund requests (FR-27).** Persist linked requests, check ownership and eligibility, prevent duplicates and expose status. Keep Completed final; full refunds only.
- [~] **J-INT-01 — Payment API/database integration journey/tests.** Payment persistence, idempotency, retry and callback tests are present, including TopUpNetCallbackIntegrationTest in [PR #41](https://github.com/zzokm/Advanced-SWE-Project/pull/41) and PaymentEventsAuditIntegrationTest in [PR #43](https://github.com/zzokm/Advanced-SWE-Project/pull/43). Confirm the payment API/database acceptance slice under U-TEST-01.
- [x] **J-OPENAPI-01 — OpenAPI for at least 20 REST endpoints.** Springdoc is in merged [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13); this branch has 39 method-level REST mapping annotations, above the 20-endpoint minimum. Refresh the generated specification as endpoints change.
- [ ] **J-TDD-01 — Payment-state TDD evidence.** Show failing test → implementation → cleanup.
- [x] **J-PAT-01 — State and Chain of Responsibility pattern notes.** Merged in [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13).

- [x] **UJ-DEC-02 — TopUpNet callback contract and implementation alignment (original ID U-DEC-02).** The project adopted the signed mock contract; [PR #41](https://github.com/zzokm/Advanced-SWE-Project/pull/41) merged receiver, state update and duplicate handling. [PR #50](https://github.com/zzokm/Advanced-SWE-Project/pull/50) adds browser callback verification with a CI-only secret. Instructor confirmation is not required.
- [x] **UJ-DEC-03 — FR-27 decision (original ID U-DEC-03).** User approved full refunds only with support approval, a separate linked refund and an idempotent wallet credit. Joy and Roaa retain their module tasks. Yehia owns support endpoints. See the register.
- [~] **UJ-TEST-01 — Payment API/database test slice under shared ownership (original ID U-TEST-01).** Payment callback and event/audit integration tests are merged in PRs #41 and #43. Confirm the payment API/database slice under U-TEST-01. See the task register.
- [~] **UJ-INT-01 — Payment slice of complete API/database journey (original ID U-INT-01).** The Compose journey and payment callback integration passed main CI. Full shared acceptance coordination remains under U-TEST-01. See the task register.
- [ ] **UJ-PERF-01 — Measure sustained 100 payments/second for one minute (original ID U-PERF-01).** Joy leads the payment load test and records results. See U-PERF-01 in the task register.
- [ ] **UJ-REPORT-01 — Assemble final report, demo, tag and upload coordination (original ID U-REPORT-01).** Joy assembles the PDF report; coordinate demo/tag/upload with Andrew. See U-REPORT-01 in the task register.

## Yehia — Biller Catalog and Biller Integration

Owns catalog, adapters, three mock billers and TopUpNet callback integration. Requirements include FR-6, FR-7 and FR-14–15. Pattern: Adapter and Factory. TDD feature: ElectroCo adapter/timeout. Hard cases: #3, #6 and #8.

- [x] **Y-PAT-01 — Adapter/Factory pattern note.** Merged in [PR #15](https://github.com/zzokm/Advanced-SWE-Project/pull/15); bridge status and limits are refreshed in [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23).
- [x] **Y-CAT-01 — Active biller list with biller/service UUIDs and required fields (FR-7).** IDs and tests merged in [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) at `1c91e64`; push CI #49321499683 passed.
- [x] **Y-ADM-01 — Admin add/edit/enable/disable billers, services and input fields with reason audit (FR-6).** [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16) merged CRUD; [PR #51](https://github.com/zzokm/Advanced-SWE-Project/pull/51) added ADMIN role and actor validation with legacy header consistency checks. [PR #50](https://github.com/zzokm/Advanced-SWE-Project/pull/50) fixes PostgreSQL integration-test actor headers. Headers provide role checks and attribution, not authenticated identity.
- [x] **Y-INT-01 — Catalog admin API/database evidence.** PostgreSQL Testcontainers API/database test merged to main in [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16); CI #49309459490 passed. [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27) changes its fixture code to avoid collision with seeded AquaCo; CI #49345064614 passed the corrected test. Full cross-module test coordination is under U-TEST-01.
- [x] **Y-BRIDGE-01 — Connect catalog IDs to gateway factory and inquiry/pay/status; validate and persist customer input.** Merged in [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) at `1c91e64`; Joy's retry-worker query change remains separately open under J-PAY-02.
- [x] **Y-ELE-01 — ElectroCo v1 adapter/timeout/mock and settlement export.** Adapter/mock merged in [PR #12](https://github.com/zzokm/Advanced-SWE-Project/pull/12); the settlement CSV endpoint from [PR #22](https://github.com/zzokm/Advanced-SWE-Project/pull/22) merged to main through [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16).
- [x] **Y-SETTLE-01 — Daily settlement CSV endpoint and configurable discrepancy rows (FR-26 demo).** ElectroCo is in merged [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16); AquaCo and TopUpNet writers/tests are in merged [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27). Main CI [#49661789493](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49661789493) passed.
- [x] **Y-FAIL-01 — Resolve biller name by UUID and normalize provider errors to stable customer-safe codes (FR-22).** Catalog name lookup, stable provider-neutral codes and adapter/payment propagation are on main via [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16), [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) and [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27). The code document status is refreshed; notification name-adapter wiring remains under A-NOT-01.
- [x] **Y-AQUA-01 — AquaCo XML adapter/mock, known errors/refusal and 2–4 second response (hard case #3).** Java adapter, safe XML parsing, timeout/refusal tests, Python mock and settlement CSV are in merged [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); main CI [#49661789493](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49661789493) passed. No status-query contract exists, so indeterminate outcomes remain `UNKNOWN`.
- [x] **Y-TOP-01 — TopUpNet initial request/accepted-response adapter.** Java adapter and mock `POST /api/payments` are in merged [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); HTTP 202 and transport-error behavior are tested. Main CI [#49661789493](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49661789493) passed. Callback application remains separate under Y-CB-01.
- [x] **Y-CB-01 — TopUpNet callback (FR-14, hard case #6).** [PR #41](https://github.com/zzokm/Advanced-SWE-Project/pull/41) merged signed receiver, state application and duplicate audit. [PR #50](https://github.com/zzokm/Advanced-SWE-Project/pull/50) adds live-stack browser callback verification with a CI-only shared secret. Project approval is recorded under U-DEC-02.
- [x] **Y-ELE-02 — ElectroCo v2.** [PR #46](https://github.com/zzokm/Advanced-SWE-Project/pull/46) merged signed requests and exact piaster conversion; [PR #50](https://github.com/zzokm/Advanced-SWE-Project/pull/50) adds signed CI journey coverage. The changed-file list is in docs/biller-contract-proposals.md. Dokploy has v2 and a signing key configured; external provider behavior remains outside the mock contract.
- [x] **Y-RES-01 — Demonstrate one unavailable biller does not interrupt another's flow.** ElectroCo HTTP 503 isolation with a successful AquaCo payment is merged in [PR #32](https://github.com/zzokm/Advanced-SWE-Project/pull/32) and passes in [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100).
- [x] **Y-TDD-01 — ElectroCo adapter/timeout TDD evidence.** New red/green/cleanup evidence in docs/testing/electroco-timeout-tdd-evidence.md and commits 6017056, 0165ef2, 2160a52 is merged in [PR #32](https://github.com/zzokm/Advanced-SWE-Project/pull/32). [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100) passed. This is newly captured evidence.
- [x] **Y-JOURNEY-01 — Register → top-up → inquiry → pay with ElectroCo, API/database evidence.** H2/API test and Compose runner are in merged [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); main CI [#49661789493](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49661789493) passed the successful path. Failure/retry acceptance is tracked separately.

- [x] **UY-DEC-01 — ElectroCo v2 mock contract decision.** User approved the project mock contract; [PR #46](https://github.com/zzokm/Advanced-SWE-Project/pull/46) merged signing and piaster conversion and [PR #50](https://github.com/zzokm/Advanced-SWE-Project/pull/50) added signed CI coverage. External provider specifications remain unverified.
- [x] **UY-FE-01 — Implement the complete web frontend for demonstration (original ID U-FE-01).** Variant D and customer flows merged in [PR #33](https://github.com/zzokm/Advanced-SWE-Project/pull/33); mobile input and sidebar/sample-wallet polish merged in [PR #47](https://github.com/zzokm/Advanced-SWE-Project/pull/47) and [PR #49](https://github.com/zzokm/Advanced-SWE-Project/pull/49). [PR #50](https://github.com/zzokm/Advanced-SWE-Project/pull/50) adds live browser callback verification. Refund integration remains separate under UY-REF-01 and J-REF-01/R-REF-01.
- [x] **UY-DEP-01 — Deployment, health check and tested rollback (original ID U-DEP-01).** [PR #32](https://github.com/zzokm/Advanced-SWE-Project/pull/32) merged the runbook and rehearsal, [PR #34](https://github.com/zzokm/Advanced-SWE-Project/pull/34) prepared Dokploy, and [PR #52](https://github.com/zzokm/Advanced-SWE-Project/pull/52) fixed preview reseeding on restart. Dokploy deployed main `1943227`; authenticated homepage, billers and preview account returned HTTP 200. Compose rollback evidence is in CI.
- [x] **UY-TEST-01 — Biller API/database acceptance test slice (original ID U-TEST-01).** The register/top-up/inquiry/pay test is merged in [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27) and current main CI [#49661789493](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49661789493) passed. This does not complete other modules' test slices or shared ownership under U-TEST-01.
- [x] **UY-INT-01 — In-container register/top-up/inquiry/pay acceptance journey (original ID U-INT-01).** Compose register/top-up/inquiry/pay, support lookup, admin totals and asynchronous settlement report journey are on main via [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27), [PR #28](https://github.com/zzokm/Advanced-SWE-Project/pull/28) and [PR #41](https://github.com/zzokm/Advanced-SWE-Project/pull/41). [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100) passed the stack journey. See U-INT-01 in the task register.

## Andrew — Events, Notifications, Reconciliation, Audit and Support/Admin

Owns notifications, reconciliation, audit, support/admin endpoints, config and broker. Requirements include FR-20–26 and FR-28. Pattern: Observer. TDD feature: notification retry. Hard cases: #5 and #7.

- [x] **A-EVT-01 — Event names/payloads and lifecycle event publication.** Payment lifecycle publication and retry/callback integration are merged in [PR #41](https://github.com/zzokm/Advanced-SWE-Project/pull/41) and [PR #43](https://github.com/zzokm/Advanced-SWE-Project/pull/43). PaymentEventsAuditIntegrationTest passes in [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100).
- [x] **A-NOT-01 — SMS/email/push stubs, templates, retry and undelivered status (FR-22/23; hard case #5).** Notification adapters and lifecycle integration are merged in [PR #42](https://github.com/zzokm/Advanced-SWE-Project/pull/42) and [PR #43](https://github.com/zzokm/Advanced-SWE-Project/pull/43). PaymentEventsAuditIntegrationTest verifies retry exhaustion to UNDELIVERED in [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100).
- [x] **A-BROKER-01 — RabbitMQ in Compose and Notification/Reconciliation consumption.** RabbitMQ/health check are in merged [PR #20](https://github.com/zzokm/Advanced-SWE-Project/pull/20); listeners are in merged [PR #26](https://github.com/zzokm/Advanced-SWE-Project/pull/26) and [PR #29](https://github.com/zzokm/Advanced-SWE-Project/pull/29). Historical main CI [#49661789493](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49661789493) passed Compose checks.
- [x] **A-AUD-01 — Audit money movements and admin actions with actor, time and reason (FR-25).** [PR #48](https://github.com/zzokm/Advanced-SWE-Project/pull/48) merged wallet/verification audit wiring and admin audit search; [PR #51](https://github.com/zzokm/Advanced-SWE-Project/pull/51) added catalog ADMIN actor enforcement and null-safe notification templates. [PR #50](https://github.com/zzokm/Advanced-SWE-Project/pull/50) corrected catalog integration-test headers.
- [x] **A-CB-01 — Callback duplicate audit/event convention.** Duplicate-safe callback audit and event handling are merged in [PR #41](https://github.com/zzokm/Advanced-SWE-Project/pull/41); PaymentEventsAuditIntegrationTest passes in [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100). Project contract approval is recorded under U-DEC-02.
- [x] **A-SUP-01 — Support payment search/history, block/unblock, runtime fee/limit config and daily totals (FR-20/21/24/28).** Support search, block/unblock, runtime config and daily totals are wired to real adapters on main via [PR #30](https://github.com/zzokm/Advanced-SWE-Project/pull/30), [PR #40](https://github.com/zzokm/Advanced-SWE-Project/pull/40), [PR #42](https://github.com/zzokm/Advanced-SWE-Project/pull/42) and [PR #41](https://github.com/zzokm/Advanced-SWE-Project/pull/41). ADR-005 accepts trusted role headers; [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100) passed. These headers do not authenticate callers.
- [x] **A-REC-01 — Nightly settlement reconciliation and discrepancy report (FR-26; hard case #7).** Reconciliation persistence, broker processing and real payment lookup are merged in [PR #29](https://github.com/zzokm/Advanced-SWE-Project/pull/29) and [PR #42](https://github.com/zzokm/Advanced-SWE-Project/pull/42). The Compose journey polls for the asynchronous report and passes in [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100).
- [x] **A-INT-01 — API/database evidence for audit, events and reconciliation.** CrossModuleAdaptersIntegrationTest and PaymentEventsAuditIntegrationTest are merged in [PR #42](https://github.com/zzokm/Advanced-SWE-Project/pull/42) and [PR #43](https://github.com/zzokm/Advanced-SWE-Project/pull/43). The extended Compose journey passes in [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100).
- [x] **A-TDD-01 — Notification retry TDD evidence and Observer note/map.** Retry is implemented in merged [PR #26](https://github.com/zzokm/Advanced-SWE-Project/pull/26); [notification-retry-tdd-evidence.md](../docs/testing/notification-retry-tdd-evidence.md) and updated Observer note/map are merged in [PR #42](https://github.com/zzokm/Advanced-SWE-Project/pull/42).
- [~] **UA-TEST-01 — Coordinate cross-module API/database test ownership and environment (original ID U-TEST-01).** [PR #42](https://github.com/zzokm/Advanced-SWE-Project/pull/42) and [PR #43](https://github.com/zzokm/Advanced-SWE-Project/pull/43) added cross-module and payment event/audit tests; [PR #50](https://github.com/zzokm/Advanced-SWE-Project/pull/50) adds signed browser journeys and [PR #51](https://github.com/zzokm/Advanced-SWE-Project/pull/51) catalog role checks. Shared ownership and independent wallet/payment acceptance evidence remain to be confirmed. See U-TEST-01.
- [x] **UA-CI-01 — Add the >70% domain coverage threshold and report (original ID U-CI-01).** JaCoCo 70% line threshold and coverage artifacts are merged in [PR #42](https://github.com/zzokm/Advanced-SWE-Project/pull/42). [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100) passed backend coverage, frontend checks and Compose. See U-CI-01 in the task register.
- [x] **UA-INT-01 — Reconciliation/audit portion of the complete API/database journey (original ID U-INT-01).** Compose register/top-up/inquiry/pay, support lookup, admin totals and asynchronous settlement report journey are on main via [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27), [PR #28](https://github.com/zzokm/Advanced-SWE-Project/pull/28) and [PR #41](https://github.com/zzokm/Advanced-SWE-Project/pull/41). [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100) passed the stack journey. See U-INT-01 in the task register.
- [x] **UA-DEC-04 — Admin authorization and audit convention decision (original ID U-DEC-04).** ADR-005 records team acceptance of trusted actor headers. Support and admin role enforcement is merged through [PR #30](https://github.com/zzokm/Advanced-SWE-Project/pull/30), [PR #40](https://github.com/zzokm/Advanced-SWE-Project/pull/40) and [PR #41](https://github.com/zzokm/Advanced-SWE-Project/pull/41). Headers provide attribution and role checks, not authenticated identity. See U-DEC-04 in the task register.
- [x] **UA-REPORT-01 — Coordinate demo, final tag and upload readiness (original ID U-REPORT-01).** Andrew's Phase 2 report contribution is recorded in [andrew-phase-2-contribution.md](../docs/report/andrew-phase-2-contribution.md); Joy owns assembling the final report, demo, tag and upload. See U-REPORT-01 in the task register.

## Yehia — frontend and biller follow-up

- [ ] **UY-REF-01 — Support refund review and approval API (FR-27).** Add authorized review, approval and rejection, audit actor/reason/time, and idempotent approval integration. Test duplicate approval, rejection and unauthorized access. Yehia owns this previously unassigned task (original ID U-REF-01). See the task register for dependencies.

- [~] **UY-FE-02 — Frontend follow-up.** Activity payment rows open a responsive detail view with reference, biller, amounts, date, state, safe reason and state history. Back navigation and breadcrumbs remain available. Preview refunds support duplicate prevention and simulated support decisions with Sonner feedback. Live refund submission stays disabled until J-REF-01, R-REF-01 and UY-REF-01 land. Implemented in [PR #54](https://github.com/zzokm/Advanced-SWE-Project/pull/54); see UY-FE-02 in the register for verification and remaining work.
- [~] **UY-NOT-01 — Customer notification inbox.** [PR #54](https://github.com/zzokm/Advanced-SWE-Project/pull/54) adds sidebar navigation, unread count, paginated customer-scoped messages, persistent read/unread actions, payment links and loading, empty and retry states. Session-protected API and browser/component tests are included. Merge and verify CI and deployment before marking complete. See UY-NOT-01 in the register.

## Scope and discussion items

- [x] Schema baseline — at least 10 tables with checked-in migrations; the merged main baseline has 12 tables.
- [x] OpenAPI inventory — Springdoc is enabled and this branch has 39 method-level REST mapping annotations, exceeding the 20-endpoint minimum; tracked by J-OPENAPI-01.
- [ ] NetCo batch scope — optional under FR-15; team decision to record.
- [ ] Discussion preparation — each member should understand and explain their own work.

## Final Phase 2 delivery checklist

These gates require merged-main and final-tag evidence. The [task register](PayLink_Phase2_Task_Register_and_Dependency_Map.md) records remaining dependencies.

### Working product and requirements

- [~] Deliver wallet, catalog, payments, fees, notifications and reconciliation with persistence. Core modules, commission wiring, callbacks and audit wiring are merged. Full-refund implementation remains open. **IDs:** R-WAL-01–04, R-FEE-01/02, Y-CB-01, J-PAY-01/02, A-NOT-01, A-REC-01.
- [x] Demonstrate registration, top-up, inquiry and payment through ElectroCo and known failure release. Payment and Compose tests pass in [main CI #50065002100](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50065002100). **IDs:** Y-JOURNEY-01, J-PAY-01, Y-AQUA-01, UY-INT-01.
- [x] Demonstrate ElectroCo, AquaCo and TopUpNet adapters and callback handling through [PR #41](https://github.com/zzokm/Advanced-SWE-Project/pull/41). **IDs:** Y-ELE-01, Y-AQUA-01, Y-TOP-01, Y-CB-01. Project mock approval is recorded under U-DEC-02.
- [~] Implement FR-1–FR-26 and document decisions on Could items FR-27/28. Full-refund policy is approved under U-DEC-03; implementation remains open under R-REF-01, J-REF-01 and UY-REF-01; NetCo scope is not recorded. **IDs:** U-DEC-03, A-SUP-01.
- [~] Keep money exact, ledger-derived and idempotent; preserve Unknown holds. Commission, retry and callback wiring are merged in PRs #28 and #41. Full-refund policy approved; implementation remains open. **IDs:** R-WAL-02, R-FEE-02, J-PAY-02.
- [x] Document at least 20 REST endpoints in OpenAPI and deliver an asynchronous flow. Callback and broker integration are merged in PRs #41 and #43. **IDs:** J-OPENAPI-01, A-EVT-01, A-BROKER-01.
- [~] Deliver the web frontend. PR #33 merged variant D and PRs #47, #49 and #50 verified follow-up flows. Payment details, refund preview and customer inbox are implemented on the review branch under UY-FE-02 and UY-NOT-01; live refunds remain blocked. **IDs:** UY-FE-01, UY-FE-02, UY-NOT-01.

### Architecture, database and integration

- [~] Show module boundaries, public interfaces, tests and layered architecture. Strategy, State, Chain, Adapter, Factory and Observer notes are merged. Complete remaining integration acceptance under U-TEST-01. **IDs:** R-STR-01, J-PAT-01, Y-PAT-01, A-TDD-01.
- [x] Have at least 10 relational tables with checked-in migrations.
- [x] Provide ADRs for architecture, communication and data ownership. ADR-005 records trusted header role checks and their authentication limitation.
- [~] Include the one-page performance, availability and modifiability analysis. docs/design/quality-analysis.md exists; update measured performance after U-PERF-01. **IDs:** UJ-REPORT-01, UA-REPORT-01.
- [~] Document the ElectroCo v2 change request with the exact changed-file inventory and demonstrate the integration/configuration boundary. The mock contract and file list exist in docs/biller-contract-proposals.md; verify the final report against the actual diff. **IDs:** Y-ELE-02, UJ-REPORT-01.
- [x] Run Notifications and Reconciliation through the broker in Compose. Payment lifecycle events and real reconciliation lookup are merged in PRs #42 and #43. **IDs:** A-EVT-01, A-BROKER-01, A-NOT-01, A-REC-01.
- [x] ElectroCo v2 integration, mock, configuration and contract tests merged in PR #46. See docs/biller-contract-proposals.md for changed files. Project mock approval is recorded under UY-DEC-01; external provider specifications are unverified. **IDs:** UY-DEC-01, Y-ELE-02.
- [x] Provide Compose application, frontend, database, broker and biller mocks. Main CI passed the stack journey.

### Tests, quality and CI/CD

- [~] Show TDD red/green/cleanup for ledger balance, payment state machine and ElectroCo timeout, including notification retry. Y-TDD-01 and A-TDD-01 are merged; R-TDD-01 and J-TDD-01 still need evidence.
- [x] Exercise hard cases #1–#8 through payment, AquaCo, wallet concurrency, notification retry, duplicate callback, reconciliation and adapter tests. PRs #28, #32, #41, #42 and #43 are merged and main CI passed. **IDs:** J-PAY-01/02, Y-AQUA-01, Y-CB-01, R-WAL-04, A-NOT-01, A-REC-01, Y-ADM-01.
- [~] Pass unit and API/database integration tests from a clean environment. Main CI passes; independent clean-clone evidence and shared test ownership confirmation remain open. **IDs:** U-TEST-01, U-CLEAN-01, R-INT-01, J-INT-01, Y-INT-01, A-INT-01.
- [x] Build, lint, test and report the 70% coverage gate. PR #42 added JaCoCo and artifacts; main CI passed. **ID:** UA-CI-01.
- [x] Document and verify Compose deployment, health check and rollback in CI. PR #32 merged the runbook and rehearsal; PR #34 prepared Dokploy. Main CI passed application and frontend rollback rehearsals. **ID:** UY-DEP-01.
- [~] Demonstrate outage isolation and 100 payments/sec for one minute. Y-RES-01 is merged and passes CI. The load result remains outstanding under UJ-PERF-01.
- [~] Main is green at handoff. [main CI #50192174837](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50192174837) passed on `1943227`. Final reviewed tag and handoff remain outstanding. **IDs:** UJ-REPORT-01, UR-CLEAN-01.

### Patterns and written evidence

- [x] Demonstrate at least five patterns with code and notes. Strategy, State, Chain, Adapter, Factory and Observer notes are on main.
- [~] Check each pattern note for problem, before-code, AI answer, critique and final code before report assembly.
- [~] Keep the prompt log complete and cross-reference AI critiques in the final report.
- [~] README includes startup and sample journey. An independent clean-clone run remains under UR-CLEAN-01.
- [ ] Complete the one-page local-versus-two-cloud deployment comparison covering cost, scaling and risk. **ID:** UJ-REPORT-01.
- [~] Assemble the final report PDF within 15 pages, including architecture, patterns, test/coverage results, pipeline, ElectroCo v2 change inventory and AI lessons with prompt-log counts. The Markdown report is a draft. **ID:** UJ-REPORT-01.
- [~] Verify at least five new prompt-log entries and five rejected or corrected AI suggestions with reasons, and cite the evidence in the report. The log exists; final counts and cross-references need review. **ID:** UJ-REPORT-01.
- [ ] Record the eight-minute demo of a mock payment, failed-payment refund and deployment pipeline; create the final tag and confirm upload readiness. **IDs:** UJ-REPORT-01, UA-REPORT-01, UR-CLEAN-01.

## Final acceptance criteria

The delivery is acceptable only when every mandatory checkbox above has evidence in the tagged repository/report and no required feature is represented solely by an unmerged PR or undocumented chat decision. A clean-clone reviewer must be able to run the documented commands, start the complete stack, register/top-up/inquire/pay with mock billers, observe safe known-failure handling, inspect OpenAPI and audit records, and see all eight hard-case tests, >70% domain coverage, image builds and deployment health/rollback evidence. The report/demo must explain architecture, patterns, ElectroCo v2 isolation, performance/availability, deployment comparison and AI-use critique.

### Deployment incident follow-up

Preview reseeding cleanup and accounting isolation are merged in [PR #52](https://github.com/zzokm/Advanced-SWE-Project/pull/52). Dokploy deploys main; authenticated homepage, biller catalog and preview account returned HTTP 200. Regression and stack checks passed on the PR. See the [deployment runbook](../docs/operations/dokploy-deployment.md).

## Customer workspace follow-up (local branch)

Main includes [PR #54](https://github.com/zzokm/Advanced-SWE-Project/pull/54); [main CI](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50200859325) passed. The current local branch adds New/Read inbox tabs, customer-scoped mark-all, payment status refresh and a revised timeline. Preview refunds have separate references, activity entries and notices, with seeded payment histories and top-up notices. These changes await review and merge.

Live refund execution remains open under J-REF-01, R-REF-01 and UY-REF-01. The preview uses browser session storage and does not credit the ledger. Live top-up/refund event production and delivery still require backend integration.
