# Phase 2 Task Register and Dependency Map

Status snapshot: **2026-12-13 (Africa/Cairo)**, checked against `origin/main` merge `ce993c1` (PR #14, #15, #18, #19 merged). PR #21 is open from `joy` at code head `4d479cb`; CI run #49132044208 passed before this documentation-only follow-up and the local test run reports 138 passing tests. The documentation changes in this commit are awaiting their own CI run; PR #21 remains unmerged and needs an independent teammate review. IDs are stable task references: R Roaa, J Joy, Y Yehia, A Andrew, U previously unassigned. Tasks formerly unassigned retain their U-ID when taken up; current owner is recorded separately.

Every task states its direct prerequisites and the tasks it enables. “None identified” means no explicit dependency is recorded, not that the item is optional. [x] means evidenced in the checked repo; [~] means partial/open-PR/awaiting review; [ ] means outstanding.

## Shared decisions and common gates

| ID | Deliverable | State / current owner | Blocked by | Blocks |
|---|---|---|---|---|
| U-DEC-01 | Approve ElectroCo v2 wire field names, signature/canonicalization/key rules and rounding | [ ] Team/instructor; proposal in `docs/biller-contract-proposals.md` | Brief omits details | U-ELE-01 |
| U-DEC-02 | Approve TopUpNet callback schema, authentication and duplicate event identifier | [ ] Team, Joy, Andrew; proposal in `docs/biller-contract-proposals.md` | Brief omits wire/security details | Y-CB-01, J-CB-01, A-EVT-01 |
| U-DEC-03 | Decide FR-27 refund semantics, full/partial scope and cross-module owner | [ ] Team/instructor; proposal in `docs/biller-contract-proposals.md` | Completed is final in §2.5; FR-27 is Could | R-REF-01, J-REF-01 |
| U-DEC-04 | Agree admin authentication identity and audit correlation convention | [ ] Andrew + Yehia | Existing `X-Admin-Id` is only caller-supplied identity, not authentication | Y-ADM-01; Andrew admin actions/audit |
| U-TEST-01 | Assign end-to-end API/database test ownership and test environment | [~] Yehia starts a PostgreSQL Testcontainers catalog integration test in PR2; team must confirm cross-module owner | Cross-module behavior and final test ownership | R-INT-01, J-INT-01, Y-INT-01, A-INT-01; final acceptance |
| U-CI-01 | Add measured >70% domain coverage gate and publish report | [ ] CI owner unassigned | Need merged domain implementation/tests | All coverage contributions; final CI acceptance |
| U-FE-01 | Implement web frontend for demonstration | [ ] Unassigned | API contracts/working backend flows | Final demo/acceptance |
| U-PERF-01 | Measure 100 payments/sec for one minute | [ ] Unassigned | Running complete stack and mock billers | Availability/performance acceptance |
| U-CLEAN-01 | Independent clean-clone run of README/Compose/acceptance journey | [ ] Teammate other than author unassigned | Complete stack and documented two commands | Final acceptance |
| U-DEP-01 | Execute local deployment, health check and tested rollback | [ ] Roaa per schedule; evidence pending | Deployment setup and complete image stack | Final delivery acceptance |
| U-REPORT-01 | Assemble final report (≤15 pages), demo, final tag/upload | [ ] Joy report assembly; demo/tag/upload owner needs confirmation | All deliverable evidence and main green | Final delivery |

## Roaa — Accounts, Wallet, Fees and Commission

| ID | Deliverable | State / owner | Blocked by | Blocks |
|---|---|---|---|---|
| R-WAL-01 | Registration, verification, wallet/ledger persistence and balance API (FR-1–5) | [x] Merged in PR #14; confirm main files/tests | None identified | R-WAL-02, J-PAY-01, Y-JOURNEY-01 |
| R-WAL-02 | Wallet operations: get balances, credit, hold, release, charge; ledger-derived amounts/idempotency | [x] Merged in PR #14 | R-WAL-01 | J-PAY-01, J-PAY-02, Y-JOURNEY-01 |
| R-WAL-03 | Top-up and wallet transaction history | [x] Merged in PR #14 | R-WAL-01, R-WAL-02 | Y-JOURNEY-01 |
| R-WAL-04 | Wallet concurrency protection and hard case #4 | [ ] Need verify merged tests; tracker evidence to confirm | R-WAL-02 and DB locking/uniqueness | Final hard-case suite |
| R-FEE-01 | Fixed, percentage, tier and promotional fee strategies/configuration (FR-16) | [x] Merged in PR #13 | None identified | J-PAY-01 |
| R-FEE-02 | 40% agent commission credited on completed bill payment only (FR-17) | [~] Commission service merged PR #13; trigger from payment completion remains unverified | R-FEE-01, J-PAY-02/payment completion event | A-EVT-01; totals; complete settlement journey |
| R-REF-01 | Wallet side of approved completed-payment refund (FR-27) | [ ] U-DEC-03 dependency; owner to confirm | U-DEC-03; R-WAL-02 | J-REF-01, final refund journey |
| R-TDD-01 | TDD evidence for ledger balance feature | [ ] Need red/green/cleanup evidence in history | R-WAL-01, R-WAL-02 | TDD delivery gate |
| R-STR-01 | Strategy pattern note for fee calculation | [ ] Not evidenced by merged branch | R-FEE-01 | Pattern documentation gate |

## Joy — Payment and Fraud

| ID | Deliverable | State / owner | Blocked by | Blocks |
|---|---|---|---|---|
| J-PAY-01 | Inquiry, payment persistence/idempotency, state machine, hold/charge/release, limits and fraud (FR-8–13, 18–19) | [~] Payment baseline merged in PR #13; bill-amount fix is in PR #21; CI run #49132044208 passed on code head `4d479cb`; 138 tests pass locally; pending independent review/merge | R-WAL-02, R-FEE-01, catalog ids | Y-BRIDGE-01, Y-JOURNEY-01 |
| J-PAY-02 | Unknown retry/query-status at 1/5/15 minutes; no re-submit of ambiguous payment | [~] retry scheduler merged; code currently calls `submitPayment` again; needs status query | Y-BRIDGE-01 (gateway status mapping) | Hard case #2; Y-JOURNEY-01 |
| J-CB-01 | Idempotent API for applying verified TopUpNet callback to payment state | [ ] U-DEC-02 then Joy implementation | U-DEC-02; Y-CB-01 | Hard case #6; A-EVT-01 |
| J-REF-01 | Payment-side approved completed-payment refund workflow, keeping Completed final | [ ] U-DEC-03 and owner agreement | U-DEC-03; R-REF-01 | Final refund journey |
| J-INT-01 | Payment API/database integration journey/tests | [ ] U-TEST-01; owner TBD | R-WAL-01/02, Y-BRIDGE-01, adapters | Final acceptance |
| J-OPENAPI-01 | OpenAPI reflects all REST endpoints; minimum 20 | [~] Springdoc and current endpoints exist; inventory/20 target unverified | Y-ADM-01, Y-CB-01, Andrew endpoints, Roaa endpoints | U-CLEAN-01, final API acceptance |
| J-TDD-01 | TDD evidence for payment state machine | [ ] Red/green/cleanup proof absent per current tracker | J-PAY-01 | TDD delivery gate |
| J-PAT-01 | State and Chain of Responsibility pattern notes | [x] Merged PR #13 docs | J-PAY-01 | Pattern documentation gate |

## Yehia — Catalog and Biller Integration

| ID | Deliverable | State / owner | Blocked by | Blocks |
|---|---|---|---|---|
| Y-CAT-01 | Active biller list with services and required fields (FR-7) | [x] In merged main, `BillerCatalogController` / tests | R-WAL-01 migration/catalog tables | J-PAY-01, Y-BRIDGE-01, frontend |
| Y-PAT-01 | Adapter and Factory note with critique, code map and limitations | [~] This PR's `docs/design/patterns/adapter-factory-pattern.md`; pending review/merge | Current ElectroCo v1 files | Documentation gate |
| Y-ADM-01 | Admin add/edit/disable billers/services/input fields with reason audit (FR-6) | [~] This PR adds CRUD and API tests; pending review/merge; placeholder `X-Admin-Id` needs Andrew approval | U-DEC-04 for production auth; catalog schema exists | Hard case #8; OpenAPI inventory; frontend admin |
| Y-INT-01 | API/database test setup and catalog admin DB integration evidence | [~] PostgreSQL Testcontainers test included in PR2; CI result pending | Docker-capable runner; U-TEST-01 review | R-INT-01, J-INT-01, final acceptance |
| Y-BRIDGE-01 | Bridge catalog UUID and current payment ports to `BillerGatewayFactory`, inquiry/pay/status; persist customer input and safe validation | [ ] Next stacked PR | J-PAY-01, Y-CAT-01, R-WAL-02 | AquaCo/TopUpNet routing, ElectroCo live journey, hard cases #2/#3/#8 |
| Y-ELE-01 | ElectroCo v1 adapter/timeout/mock | [x] Merged PR #12; review main source and CI compose evidence | Y-BRIDGE-01 for actual payment use | Y-JOURNEY-01, hard case #2 |
| Y-AQUA-01 | AquaCo XML adapter/mock, explicit errors/refusal above bill and 2–4s response (hard case #3) | [ ] Next adapter PR | Agree proposal `docs/biller-contract-proposals.md`; Y-BRIDGE-01 | J-PAY-01 failure release, A-NOT-01 SMS behavior, three-biller acceptance |
| Y-CB-01 | TopUpNet async adapter/mock and callback endpoint with authentication, duplicate detection (FR-14, hard case #6) | [ ] Contract proposal in PR1; implementation waits on U-DEC-02 and Joy op | U-DEC-02, J-CB-01, Andrew audit/event contract | Hard case #6, FR-15 |
| Y-TOP-01 | TopUpNet initial payment request/accepted response adapter | [ ] Adapter PR | Y-BRIDGE-01; TopUpNet protocol proposal | Y-CB-01, FR-15 |
| Y-ELE-02 | ElectroCo v2 changed fields, piaster conversion, signatures; exact changed file report | [ ] Retains unassigned origin ID U-DEC-01; current owner Yehia per user | U-DEC-01 | Change-request acceptance |
| Y-RES-01 | Prove one unavailable biller does not interrupt other biller flow | [ ] | Y-BRIDGE-01, Y-AQUA-01, Y-TOP-01 | Resilience acceptance |
| Y-JOURNEY-01 | Complete register/top-up/inquire/pay with ElectroCo, API+DB tests | [ ] | R-WAL-01–03, J-PAY-01, Y-BRIDGE-01, Y-ELE-01 | U-CLEAN-01, demo |
| Y-TDD-01 | ElectroCo adapter/timeout red/green/cleanup evidence | [ ] Verify current PR #12 git history; not established by checklist evidence | Y-ELE-01 | TDD delivery gate |

## Andrew — Events, Notifications, Reconciliation, Audit and Support/Admin

| ID | Deliverable | State / owner | Blocked by | Blocks |
|---|---|---|---|---|
| A-EVT-01 | Event names/payloads and payment lifecycle event publication | [ ] No merged evidence checked in this snapshot | J-PAY-01; callback event decision U-DEC-02 | A-NOT-01, R-FEE-02, reconciliation |
| A-NOT-01 | SMS/email/push stubs, retry and undelivered status (FR-22/23, hard case #5) | [ ] | A-EVT-01; AquaCo reason mapping Y-AQUA-01 | Hard case #5, demo |
| A-BROKER-01 | Broker in Compose and Notification/Reconciliation consumption | [ ] | A-EVT-01; container setup | A-NOT-01, A-REC-01 |
| A-AUD-01 | Audit every money movement and admin action with actor/time/reason (FR-25) | [ ] Wallet ledger and current catalog draft are separate evidence; central completeness pending | Team audit event/schema conventions; Y-ADM-01 | Y-CB-01, support evidence, final audit acceptance |
| A-CB-01 | Confirm callback duplicate audit/event convention | [ ] | U-DEC-02; A-EVT-01/A-AUD-01 | Y-CB-01, hard case #6 |
| A-SUP-01 | Support payment search/history, block/unblock, runtime fee/limit config, daily totals (FR-20/21/24/28) | [ ] | J-PAY-01; authorization U-DEC-04 | OpenAPI and admin acceptance |
| A-REC-01 | Night settlement reconciliation and discrepancy report (FR-26, hard case #7) | [ ] | A-EVT-01 or agreed source of payment events; settlement format | Hard case #7 |
| A-INT-01 | API/database integration evidence for audit, events and reconciliation | [ ] | A-EVT-01, A-AUD-01, A-REC-01; U-TEST-01 | Final acceptance |
| A-TDD-01 | TDD evidence for notification retry; Observer note and pattern map | [ ] | A-NOT-01, A-EVT-01 | TDD/pattern delivery gates |

## Formerly unassigned tasks (stable U IDs)

| ID | Deliverable | State / current owner | Blocked by | Blocks |
|---|---|---|---|---|
| U-DEC-01 | ElectroCo v2 contract decision | [ ] Yehia owns follow-up implementation; approval needed from team/instructor | Brief does not specify fields/signing | Y-ELE-02 |
| U-DEC-02 | TopUpNet callback contract decision | [ ] Yehia owns proposal; team/Joy/Andrew approval needed | Brief omits payload/auth/dedup key | Y-CB-01, J-CB-01, A-CB-01 |
| U-DEC-03 | FR-27 semantics and owner decision | [ ] Yehia owns decision proposal; team/instructor must accept, with Roaa/Joy coordination | Completed-final rule vs Could refund story | R-REF-01, J-REF-01 |
| U-TEST-01 | Assign and integrate API/database journey harness | [~] Yehia owns catalog PostgreSQL integration test initially; full cross-module owner needs confirmation | Cross-module wallet/payment/biller journey implementation | All integration acceptance IDs |
| U-INT-01 | In-container API/database smoke/acceptance journey | [ ] Yehia if team confirms test ownership | Complete running flows and Compose callbacks | Y-JOURNEY-01, U-CLEAN-01 |
| U-FE-01 | Simple web frontend (not CLI) | [ ] Unassigned | Backend journey/API docs | Demo and product acceptance |
| U-PERF-01 | Sustained 100 payments/second load result | [ ] Unassigned | Complete runnable services | NFR/performance acceptance |
| U-CI-01 | >70% domain coverage report and CI threshold | [ ] Owner unassigned | Coverage configuration and complete tests | CI acceptance |
| U-CLEAN-01 | Independent clean clone/two-command run | [ ] Person unassigned, must be other than author | README, final Compose stack, acceptance journey | Delivery gate |
| U-DEP-01 | Deployment/health/rollback rehearsal | [ ] Roaa per team schedule | Final image/services and environment | Delivery gate |
| U-REPORT-01 | Final report, demo, tag and upload coordination | [ ] Joy assigned PDF assembly; demo/tag/upload ownership partly unassigned | Evidence from all owners and green main | Submission readiness |

## Proposed PR sequence (stacked drafts)

1. **Catalog contracts and test foundation** (this branch): Y-ADM-01/Y-PAT-01, contract proposals, ID/dependency register, prompt log; add isolated admin API tests. It unblocks review of catalog administration and gives later adapter work explicit proposals. It does not claim external approvals or complete DB integration coverage.
2. **Payment/biller bridge and integration proof**: Y-BRIDGE-01/Y-INT-01 plus J-PAY-02 status-query correction and API/DB contract tests. This unblocks AquaCo/TopUpNet routing and real ElectroCo journey. Base on PR1.
3. **AquaCo and TopUpNet adapters**: Y-AQUA-01/Y-TOP-01/Y-CB-01 after U-DEC-02 and Joy/Andrew callback operations; implement mock contracts and hard cases #3/#6/#8. Base on PR2.
4. **ElectroCo v2**: Y-ELE-02 only after U-DEC-01 is team-approved and recorded; add isolation test and changed-file report. Base on PR3.
5. **FR-27 refund**: R-REF-01/J-REF-01 only after U-DEC-03 and cross-owner agreement. Separate if policy is decided after other stacked work; it does not block catalog or adapter tasks.

An item listed in a draft PR remains pending review/merge. Refresh dependencies after each draft opens and after CI/review checks.
