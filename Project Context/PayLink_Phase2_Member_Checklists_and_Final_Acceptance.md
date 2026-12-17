# PayLink Phase 2 Member Checklists and Final Acceptance

This is the member-by-member working checklist. It repeats the stable task IDs so members can use them in issues, pull requests and reports. The [canonical task register](PayLink_Phase2_Task_Register_and_Dependency_Map.md) contains full deliverable definitions and is the only dependency map. This checklist keeps the detailed member task text and statuses; blocker relationships live only in the register.

**Status snapshot:** 2026-12-17 (Africa/Cairo). Checked against `main` at `b9331c3` after PR #44. [Main CI #50031710231](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50031710231) passed backend format/tests/coverage/package and frontend checks, but failed the Compose register/top-up/payment journey. Open PR #41 is at `fb7e9cd` and GitHub currently marks it `dirty`; its prior backend run [#49868285550](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49868285550) failed because Spring found two `DailyTotalsPort` beans. The production adapter fix is unmerged, and a post-fix PR CI result is not yet available. Hosted deployment preparation remains in [PR #34](https://github.com/zzokm/Advanced-SWE-Project/pull/34).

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
- [~] **R-WAL-04 — Wallet concurrency and hard case #4.** A concurrency test is proposed in open [PR #28](https://github.com/zzokm/Advanced-SWE-Project/pull/28); it is not on `main`, and the PR currently has conflicts and no approval. Main-branch concurrency and hard-case evidence remain outstanding.
- [x] **R-FEE-01 — Fixed, percentage, tiered and promotional fee strategies/configuration (FR-16).** Merged in [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13).
- [~] **R-FEE-02 — 40% agent commission after completed payment only (FR-17).** Calculator/service is in merged [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13). Completion accounting and exactly-once trigger are proposed in open [PR #28](https://github.com/zzokm/Advanced-SWE-Project/pull/28), which is unmerged, conflicting and unapproved. Commission is not yet wired on `main`.
- [ ] **R-REF-01 — Wallet side of approved completed-payment refund (FR-27).**
- [ ] **R-TDD-01 — Ledger-balance TDD evidence.** Show failing test → implementation → cleanup in history.
- [~] **R-STR-01 — Strategy pattern note.** A note is proposed in open [PR #28](https://github.com/zzokm/Advanced-SWE-Project/pull/28), which remains unmerged, conflicting and unapproved. Verify its required critique and code-map content after merge.
- [ ] **R-INT-01 — Wallet API/database integration evidence.**

- [ ] **UR-CLEAN-01 — Independent clean-clone/two-command acceptance run (original ID U-CLEAN-01).** Roaa leads this check; the runner must be someone other than the author. See U-CLEAN-01 in the task register.
- [ ] **UR-CI-01 — Contribute wallet-domain coverage toward the 70% gate (original ID U-CI-01).** Roaa supplies wallet tests; Andrew coordinates the CI threshold/report under UA-CI-01. See U-CI-01 in the task register.
- [ ] **UR-TEST-01 — Wallet API/database test slice under shared ownership (original ID U-TEST-01).** Roaa supplies wallet tests. See U-TEST-01 in the task register.
- [ ] **UR-INT-01 — Wallet slice of complete API/database journey (original ID U-INT-01).** See U-INT-01 in the task register.

## Joy — Payment Processing; Fraud Checks

Owns inquiry/pay orchestration, payment lifecycle, idempotency, retries and fraud. Requirements include FR-8–13, FR-18 and FR-19. Patterns: State and Chain of Responsibility. TDD feature: payment state machine. Hard cases: #1 and #2.

- [x] **J-PAY-01 — Inquiry/payment persistence, idempotency, state machine, hold/charge/release, limits and fraud (FR-8–13, FR-18–19).** Baseline merged in [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13); bill-amount-only fix merged in [PR #21](https://github.com/zzokm/Advanced-SWE-Project/pull/21) (`d6d00ba`).
- [~] **J-PAY-02 — Unknown status-query retries after 1/5/15 minutes (FR-13; hard case #2).** Scheduler merged in [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13), but still resubmits via `submitPayment`. [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) exposes timed `queryStatus`; Joy's retry worker must use it.
- [ ] **J-CB-01 — Idempotent payment-state update operation for TopUpNet callback (FR-14; hard case #6).**
- [ ] **J-REF-01 — Payment side of approved completed-payment refund.** Keep `Completed` final.
- [ ] **J-INT-01 — Payment API/database integration journey/tests.**
- [x] **J-OPENAPI-01 — OpenAPI for at least 20 REST endpoints.** Springdoc is in merged [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13); current `main` has 27 method-level REST endpoint mappings, above the 20-endpoint minimum. Refresh the generated specification as endpoints change.
- [ ] **J-TDD-01 — Payment-state TDD evidence.** Show failing test → implementation → cleanup.
- [x] **J-PAT-01 — State and Chain of Responsibility pattern notes.** Merged in [PR #13](https://github.com/zzokm/Advanced-SWE-Project/pull/13).

- [~] **UJ-DEC-02 — TopUpNet callback contract and implementation alignment (original ID U-DEC-02).** Current proposal is implemented for the mock in merged [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); confirm Joy's payment-state update, Andrew's audit/event handling and record team agreement. See U-DEC-02 in the task register.
- [ ] **UJ-DEC-03 — FR-27 refund scope and ownership decision (original ID U-DEC-03).** Joy and Roaa to propose payment/wallet behavior; team or instructor approval remains required. See U-DEC-03 in the task register.
- [ ] **UJ-TEST-01 — Payment API/database test slice under shared ownership (original ID U-TEST-01).** Joy supplies payment tests. See U-TEST-01 in the task register.
- [ ] **UJ-INT-01 — Payment slice of complete API/database journey (original ID U-INT-01).** Joy coordinates the full acceptance run. See U-INT-01 in the task register.
- [ ] **UJ-PERF-01 — Measure sustained 100 payments/second for one minute (original ID U-PERF-01).** Joy leads the payment load test and records results. See U-PERF-01 in the task register.
- [ ] **UJ-REPORT-01 — Assemble final report, demo, tag and upload coordination (original ID U-REPORT-01).** Joy assembles the PDF report; coordinate demo/tag/upload with Andrew. See U-REPORT-01 in the task register.

## Yehia — Biller Catalog and Biller Integration

Owns catalog, adapters, three mock billers and TopUpNet callback integration. Requirements include FR-6, FR-7 and FR-14–15. Pattern: Adapter and Factory. TDD feature: ElectroCo adapter/timeout. Hard cases: #3, #6 and #8.

- [x] **Y-PAT-01 — Adapter/Factory pattern note.** Merged in [PR #15](https://github.com/zzokm/Advanced-SWE-Project/pull/15); bridge status and limits are refreshed in [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23).
- [x] **Y-CAT-01 — Active biller list with biller/service UUIDs and required fields (FR-7).** IDs and tests merged in [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) at `1c91e64`; push CI #49321499683 passed.
- [x] **Y-ADM-01 — Admin add/edit/enable/disable billers, services and input fields with reason audit (FR-6).** Merged to main in [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16) at `50c6270`. `X-Admin-Id` remains caller-supplied audit attribution, not authentication.
- [x] **Y-INT-01 — Catalog admin API/database evidence.** PostgreSQL Testcontainers API/database test merged to main in [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16); CI #49309459490 passed. [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27) changes its fixture code to avoid collision with seeded AquaCo; CI #49345064614 passed the corrected test. Full cross-module test coordination is under U-TEST-01.
- [x] **Y-BRIDGE-01 — Connect catalog IDs to gateway factory and inquiry/pay/status; validate and persist customer input.** Merged in [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) at `1c91e64`; Joy's retry-worker query change remains separately open under J-PAY-02.
- [x] **Y-ELE-01 — ElectroCo v1 adapter/timeout/mock and settlement export.** Adapter/mock merged in [PR #12](https://github.com/zzokm/Advanced-SWE-Project/pull/12); the settlement CSV endpoint from [PR #22](https://github.com/zzokm/Advanced-SWE-Project/pull/22) merged to main through [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16).
- [x] **Y-SETTLE-01 — Daily settlement CSV endpoint and configurable discrepancy rows (FR-26 demo).** ElectroCo is in merged [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16); AquaCo and TopUpNet writers/tests are in merged [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27). Main CI [#49661789493](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49661789493) passed.
- [x] **Y-FAIL-01 — Resolve biller name by UUID and normalize provider errors to stable customer-safe codes (FR-22).** Catalog name lookup, stable provider-neutral codes and adapter/payment propagation are on main via [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16), [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) and [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27). The code document status is refreshed; notification name-adapter wiring remains under A-NOT-01.
- [x] **Y-AQUA-01 — AquaCo XML adapter/mock, known errors/refusal and 2–4 second response (hard case #3).** Java adapter, safe XML parsing, timeout/refusal tests, Python mock and settlement CSV are in merged [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); main CI [#49661789493](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49661789493) passed. No status-query contract exists, so indeterminate outcomes remain `UNKNOWN`.
- [x] **Y-TOP-01 — TopUpNet initial request/accepted-response adapter.** Java adapter and mock `POST /api/payments` are in merged [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); HTTP 202 and transport-error behavior are tested. Main CI [#49661789493](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49661789493) passed. Callback application remains separate under Y-CB-01.
- [~] **Y-CB-01 — TopUpNet async adapter/mock and authenticated, duplicate-safe callback (FR-14; hard case #6).** Mock callback signing and duplicate-demo mode are in merged [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27). PayLink callback receiver/state application still needs Joy’s safe update operation and Andrew’s audit/event handling.
- [ ] **Y-ELE-02 — ElectroCo v2 changed fields, piaster conversion and request signing; report exact changed files.**
- [~] **Y-RES-01 — Demonstrate one unavailable biller does not interrupt another's flow.** The H2/API test simulates ElectroCo HTTP 503, confirms the inquiry fails safely, then completes an AquaCo inquiry/payment and checks balances in open [PR #32](https://github.com/zzokm/Advanced-SWE-Project/pull/32). Local test and prior-head CI [#49677055761](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49677055761) pass; current head CI [#49683986666](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49683986666) is `action_required` and launched no job (approval owner unassigned). Peer review is pending. The register describes the remaining scope.
- [~] **Y-TDD-01 — ElectroCo adapter/timeout TDD evidence.** The new red/green/cleanup commits and [evidence note](../docs/testing/electroco-timeout-tdd-evidence.md) are in open [PR #32](https://github.com/zzokm/Advanced-SWE-Project/pull/32); focused and full adapter tests pass locally, and the prior head passed CI [#49677055761](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49677055761). Current head CI [#49683986666](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49683986666) is `action_required` and launched no job (approval owner unassigned). Peer review is pending. This is newly captured evidence, not a claim about historical development.
- [x] **Y-JOURNEY-01 — Register → top-up → inquiry → pay with ElectroCo, API/database evidence.** H2/API test and Compose runner are in merged [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); main CI [#49661789493](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49661789493) passed the successful path. Failure/retry acceptance is tracked separately.

- [ ] **UY-DEC-01 — ElectroCo v2 contract decision and approval (original ID U-DEC-01).** Yehia prepares the adapter requirements; team/instructor approval is needed for fields, signing, keys and rounding. See U-DEC-01 in the task register.
- [x] **UY-FE-01 — Implement the complete web frontend for demonstration (original ID U-FE-01).** Yehia owns the frontend. Variant D merged to main in [PR #33](https://github.com/zzokm/Advanced-SWE-Project/pull/33); its browser and Compose CI [#49681082068](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49681082068) passed before merge.
- [~] **UY-DEP-01 — Deployment, health check and tested rollback (original ID U-DEP-01).** A local Compose deploy/health/rollback runbook, app image tag configuration and CI rehearsal are in open [PR #32](https://github.com/zzokm/Advanced-SWE-Project/pull/32). Prior head `f507dea` passed CI [#49677055761](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49677055761), including Compose health and rollback rehearsal after a health-readiness fix. The new head's CI run [#49683986666](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49683986666) is `action_required`, with no job or approval owner exposed; approval ownership is unassigned. The documented local commands have not been executed. Peer review remains pending. See U-DEP-01 in the task register for remaining requirements.
- [x] **UY-TEST-01 — Biller API/database acceptance test slice (original ID U-TEST-01).** The register/top-up/inquiry/pay test is merged in [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27) and current main CI [#49661789493](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49661789493) passed. This does not complete other modules' test slices or shared ownership under U-TEST-01.
- [x] **UY-INT-01 — In-container register/top-up/inquiry/pay acceptance journey (original ID U-INT-01).** The Compose journey merged in [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); main CI passed. See U-INT-01 in the task register.

## Andrew — Events, Notifications, Reconciliation, Audit and Support/Admin

Owns notifications, reconciliation, audit, support/admin endpoints, config and broker. Requirements include FR-20–26 and FR-28. Pattern: Observer. TDD feature: notification retry. Hard cases: #5 and #7.

- [~] **A-EVT-01 — Event names/payloads and lifecycle event publication.** Contract/ADR-004 are in merged [PR #19](https://github.com/zzokm/Advanced-SWE-Project/pull/19), with consumers in merged [PR #26](https://github.com/zzokm/Advanced-SWE-Project/pull/26) and [PR #29](https://github.com/zzokm/Advanced-SWE-Project/pull/29). Payment lifecycle publishers are still absent on `main`.
- [~] **A-NOT-01 — SMS/email/push stubs, templates, retry and undelivered status (FR-22/23; hard case #5).** Delivery persistence, retry and channel stub are in merged [PR #26](https://github.com/zzokm/Advanced-SWE-Project/pull/26). Replace placeholder recipient/name lookups, wire lifecycle events and verify failure/retry/undelivered behavior end to end.
- [x] **A-BROKER-01 — RabbitMQ in Compose and Notification/Reconciliation consumption.** RabbitMQ/health check are in merged [PR #20](https://github.com/zzokm/Advanced-SWE-Project/pull/20); listeners are in merged [PR #26](https://github.com/zzokm/Advanced-SWE-Project/pull/26) and [PR #29](https://github.com/zzokm/Advanced-SWE-Project/pull/29). Current main CI [#49661789493](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49661789493) passed Compose checks.
- [~] **A-AUD-01 — Audit every money movement/admin action with actor, time and reason (FR-25).** Ledger audit is in [PR #14](https://github.com/zzokm/Advanced-SWE-Project/pull/14), catalog admin audit in [PR #16](https://github.com/zzokm/Advanced-SWE-Project/pull/16), support actions in [PR #30](https://github.com/zzokm/Advanced-SWE-Project/pull/30). Confirm full coverage and authenticated actor identity; current caller-supplied headers provide attribution only.
- [ ] **A-CB-01 — Callback duplicate audit/event convention.**
- [~] **A-SUP-01 — Support payment search/history, block/unblock, runtime fee/limit config and daily totals (FR-20/21/24/28).** Endpoints, role checks and audit are in merged [PR #30](https://github.com/zzokm/Advanced-SWE-Project/pull/30). Daily totals persistence is implemented in open [PR #41](https://github.com/zzokm/Advanced-SWE-Project/pull/41) at `fb7e9cd`, not merged to `main`; its production adapter is marked primary to resolve the duplicate `DailyTotalsPort` beans seen in CI [#49868285550](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49868285550). All 322 backend tests, formatting and packaging pass locally; no post-fix PR CI is available, and GitHub marks PR #41 `dirty` with no team-member owner identified for resolving its base state. Block state remains in-memory and unenforced; runtime fee/limit configuration remains outstanding.
- [~] **A-REC-01 — Nightly settlement reconciliation and discrepancy report (FR-26; hard case #7).** Parser, reports, endpoints, scheduler and broker listener are in merged [PR #29](https://github.com/zzokm/Advanced-SWE-Project/pull/29). Placeholder payment lookup prevents matching stored payments. Add real lookups, validate biller/date before resolving `UNKNOWN`, and test discrepancies against persisted payments.
- [~] **A-INT-01 — API/database evidence for audit, events and reconciliation.** Reconciliation tests are in merged [PR #29](https://github.com/zzokm/Advanced-SWE-Project/pull/29), support API tests in [PR #30](https://github.com/zzokm/Advanced-SWE-Project/pull/30). Add cross-module tests for real payment lookup, lifecycle events, full audit and enforced support actions.
- [ ] **A-TDD-01 — Notification retry TDD evidence and Observer note/map.** Retry is implemented in merged [PR #26](https://github.com/zzokm/Advanced-SWE-Project/pull/26), but historical red/green/cleanup evidence and the Observer note/map are not recorded.

- [~] **UA-TEST-01 — Coordinate cross-module API/database test ownership and environment (original ID U-TEST-01).** Yehia's biller journey slice is merged in [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); confirm the shared environment and complete module coverage. See U-TEST-01 in the task register.
- [ ] **UA-CI-01 — Add the >70% domain coverage threshold and report (original ID U-CI-01).** Andrew coordinates the CI gate; all members contribute domain tests. See U-CI-01 in the task register.
- [ ] **UA-INT-01 — Reconciliation/audit portion of the complete API/database journey (original ID U-INT-01).** Andrew supplies and verifies this module slice. See U-INT-01 in the task register.
- [~] **UA-DEC-04 — Admin authorization and audit convention decision (original ID U-DEC-04).** ADR-005 is present, and role enforcement landed in [PR #30](https://github.com/zzokm/Advanced-SWE-Project/pull/30); Andrew leads team review. Trusted actor headers do not authenticate callers. See U-DEC-04 in the task register.
- [ ] **UA-REPORT-01 — Coordinate demo, final tag and upload readiness (original ID U-REPORT-01).** Coordinate with Joy, who assembles the PDF. See U-REPORT-01 in the task register.

## Scope and discussion items

- [x] Schema baseline — at least 10 tables with checked-in migrations; the merged main baseline has 12 tables.
- [x] OpenAPI inventory — Springdoc is enabled and current main has 27 method-level REST endpoint mappings, exceeding the 20-endpoint minimum; tracked by J-OPENAPI-01.
- [ ] NetCo batch scope — optional under FR-15; team decision to record.
- [ ] Discussion preparation — each member should understand and explain their own work.

## Final Phase 2 delivery checklist

The checkboxes below are overall acceptance gates. Their task IDs identify the contributing work; review the task register for dependency relationships. Final acceptance requires evidence on merged `main` and the tagged delivery, not only in open PRs.

### Working product and requirements

- [~] Deliver Accounts/Wallet, Biller Catalog/Integration, Payment/Fraud, Fees/Commissions, Notifications and Reconciliation with persistence. Core services and persistence exist on main; commission wiring, retries, notification integrations and live reconciliation lookup remain incomplete. **IDs:** R-WAL-01–04, R-FEE-01/02, Y-CAT-01/Y-ADM-01/Y-BRIDGE-01, J-PAY-01/02, A-NOT-01/A-REC-01.
- [~] Demonstrate registration → top-up → inquiry → pay through ElectroCo and a known failure that releases held funds correctly. The successful Compose path passes in [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); known-failure end-to-end evidence remains outstanding. **IDs:** R-WAL-01–03, J-PAY-01/02, Y-JOURNEY-01/Y-ELE-01, UY-INT-01.
- [~] Demonstrate three billers: ElectroCo, AquaCo, TopUpNet; NetCo batch is optional. All three adapters/mocks exist on main; callback application is still incomplete. **IDs:** Y-ELE-01, Y-AQUA-01, Y-TOP-01, Y-CB-01.
- [~] Implement FR-1–FR-26; make and document a team decision on Could items FR-27/FR-28. Many core requirements are implemented; see partial task rows and the remaining support, notification, retry and reconciliation work. FR-27 decision remains open. **IDs:** member task IDs above, U-DEC-03, A-SUP-01.
- [~] Keep money exact, ledger-derived and idempotent; enforce payment state rules and never release funds while Unknown. Main has exact-decimal ledger/payment operations; Unknown retry still resubmits instead of querying status. See R-WAL-02 and J-PAY-02. **IDs:** R-WAL-02, J-PAY-01/02.
- [~] Configure section 2.6 fees, limits, commission, velocity, timeout, retries and rounding. Fee/limit rules and timeout are present; commission completion wiring and safe status-query retries remain incomplete. **IDs:** R-FEE-01/02, J-PAY-01/02.
- [~] Document at least 20 REST endpoints in OpenAPI and deliver one asynchronous flow. Springdoc and 27 method-level endpoint mappings are present; callback sender exists, but PayLink callback application and lifecycle event publication remain incomplete. **IDs:** J-OPENAPI-01, Y-CB-01, A-EVT-01/A-BROKER-01.
- [x] Deliver the simple web frontend. Variant D merged to main in [PR #33](https://github.com/zzokm/Advanced-SWE-Project/pull/33); its browser and Compose CI [#49681082068](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49681082068) passed before merge. **ID:** UY-FE-01.

### Architecture, database and integration

- [~] Show module/package boundaries, public interfaces, tests and declared layered/hexagonal architecture. The code and ADRs exist; wallet concurrency, full integration evidence and the Strategy note remain pending. **IDs:** Y-PAT-01, J-PAT-01, A-TDD-01 and each module's implementation tasks.
- [x] Have at least 10 relational tables with checked-in migrations; current main has 12.
- [x] Provide three ADRs for architecture style, module communication and data ownership; they exist on main. **Follow-up:** review ADR-004/005 acceptance with the team.
- [ ] Include a one-page performance, availability and modifiability analysis. **IDs:** UJ-REPORT-01, UA-REPORT-01.
- [~] Run Notifications and Reconciliation through the chosen broker/event split in Compose. RabbitMQ and both consumers are present, but payment lifecycle events are not published and reconciliation payment lookup is a placeholder. **IDs:** A-EVT-01, A-BROKER-01, A-NOT-01, A-REC-01.
- [ ] Complete ElectroCo v2 in integration/config only and report exact changed files. **IDs:** UY-DEC-01, Y-ELE-02.
- [x] Provide a Compose stack with application, database, broker and all required mock billers. Current main CI [#49661789493](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49661789493) passes the Compose health and journey stages for the stack. **IDs:** A-BROKER-01, Y-ELE-01, Y-AQUA-01, Y-TOP-01.

### Tests, quality and CI/CD

- [~] Show TDD red/green/cleanup for ledger balance, payment state machine and ElectroCo adapter/timeout; include notification retry where available. New ElectroCo evidence is in open [PR #32](https://github.com/zzokm/Advanced-SWE-Project/pull/32), whose prior head passed CI [#49677055761](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49677055761); the current head run [#49683986666](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49683986666) is `action_required` and launched no job (approval owner unassigned). Peer review is pending. Ledger, payment-state and notification-retry evidence remains outstanding. **IDs:** R-TDD-01, J-TDD-01, Y-TDD-01, A-TDD-01.
- [~] Pass automated hard-case tests #1–#8: duplicate request; timeout→Unknown; AquaCo refusal/release/notification; wallet concurrency; notification provider failure; duplicate TopUpNet callback; reconciliation discrepancy; add biller without core changes. Some module tests exist; wallet concurrency is only in open PR #28, while callback application and live reconciliation coverage remain incomplete. **IDs:** J-PAY-01/02, Y-AQUA-01/Y-CB-01/Y-ADM-01, R-WAL-04, A-NOT-01/A-REC-01.
- [~] Pass unit and API/database integration tests from a clean environment. Main CI [#50031710231](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50031710231) passed backend tests and coverage; full module-by-module integration coverage and independent clean-clone evidence remain incomplete. Open PR #41's earlier backend run [#49868285550](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49868285550) failed during Spring context startup from duplicate `DailyTotalsPort` beans; commit `fb7e9cd` resolves bean selection and all 322 backend tests pass locally, but post-fix PR CI is pending. GitHub marks the PR `dirty`, with no team-member owner identified for resolving its base state. **IDs:** UA-TEST-01, UJ-TEST-01, UR-TEST-01, UY-TEST-01; UA-INT-01, UJ-INT-01, UR-INT-01, UY-INT-01; R-INT-01, Y-INT-01, J-INT-01, A-INT-01.
- [~] Build, lint, test, publish image builds and report >70% domain coverage on every push. Main CI [#50031710231](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50031710231) passed backend format/tests/coverage/package and frontend jobs, but its Compose E2E job failed at the register/top-up/payment journey; the >70% coverage gate passed in that backend run. **ID:** UA-CI-01; every member contributes domain tests.
- [~] Document and verify local deployment, health check and rollback. Runbook and automated CI rehearsal are in open [PR #32](https://github.com/zzokm/Advanced-SWE-Project/pull/32); prior head CI [#49677055761](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49677055761) passed Compose health and rollback after a health-readiness fix. Current head CI [#49683986666](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49683986666) is `action_required` and started no job; approval owner is unassigned. Local commands remain unexecuted; peer review is pending. **ID:** UY-DEP-01.
- [~] Demonstrate outage isolation and 100 payments/sec for one minute. Isolation coverage is in open [PR #32](https://github.com/zzokm/Advanced-SWE-Project/pull/32), and prior head CI [#49677055761](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49677055761) passed; current head CI [#49683986666](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/49683986666) is `action_required` with no job started (approval owner unassigned). The one-minute 100 payments/sec result remains outstanding. **IDs:** Y-RES-01, UJ-PERF-01.
- [~] Main is green at handoff; final tag points to reviewed delivery snapshot. `main` is at `b9331c3`, but its latest CI [#50031710231](https://github.com/zzokm/Advanced-SWE-Project/actions/runs/50031710231) failed the Compose register/top-up/payment journey; the final reviewed-delivery tag and handoff remain outstanding. **IDs:** UJ-REPORT-01, UR-CLEAN-01.

### Patterns and written evidence

- [~] Demonstrate five patterns with real code: Strategy, State, Chain of Responsibility, Adapter, Factory and Observer (at least five distinct). State, Chain of Responsibility, Adapter and Factory are documented; Strategy is only in open PR #28 and Observer documentation/evidence remains outstanding. **IDs:** R-STR-01, J-PAT-01, Y-PAT-01, A-TDD-01.
- [~] Each pattern note includes problem, before-code, AI prompt/answer, critique and final code; map patterns to folders. Existing notes cover only some patterns; check the full template after the Strategy and Observer notes land.
- [~] Keep `/docs/prompt-log.md` honest and complete; include rejected/fixed suggestions and report references. The log has project entries, but final completeness and report cross-references still need review.
- [~] README must let a clean clone run with two commands and include a sample journey. The commands and journey exist, but README still incorrectly says the AquaCo/TopUpNet branch is awaiting merge; U-CLEAN-01 requires correcting and independently verifying a clean clone. **ID:** UR-CLEAN-01.
- [ ] Include local-vs-two-cloud deployment comparison; report ≤15 pages; record eight-minute demo and final upload readiness. **IDs:** UJ-REPORT-01, UA-REPORT-01.

## Final acceptance criteria

The delivery is acceptable only when every mandatory checkbox above has evidence in the tagged repository/report and no required feature is represented solely by an unmerged PR or undocumented chat decision. A clean-clone reviewer must be able to run the documented commands, start the complete stack, register/top-up/inquire/pay with mock billers, observe safe known-failure handling, inspect OpenAPI and audit records, and see all eight hard-case tests, >70% domain coverage, image builds and deployment health/rollback evidence. The report/demo must explain architecture, patterns, ElectroCo v2 isolation, performance/availability, deployment comparison and AI-use critique.
