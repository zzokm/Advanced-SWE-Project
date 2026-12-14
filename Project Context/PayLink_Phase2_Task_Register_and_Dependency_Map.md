# Phase 2 Task Register and Dependency Map

Status snapshot: **2026-12-14 (Africa/Cairo)**, checked against `origin/main` merge `aa40e76` (PR #24 merged). PR #16 is rebased on latest main at `8eda47e`; CI run #49309459490 passed. Its prior reviews were dismissed after the branch update, so fresh peer review is required. PR #22 is closed as merged into the #16 branch, not main; its work remains unmerged on main. PR #23 is rebased on #16; CI run #49312241502 passed on head `6112508`. Both #16 and #23 remain open and unmerged; #23 has no submitted reviews. IDs are stable task references: R Roaa, J Joy, Y Yehia, A Andrew, U previously unassigned. Tasks formerly unassigned retain their U-ID; current owner is recorded separately.

Every task states its direct prerequisites and the tasks it enables. “None identified” means no explicit dependency is recorded, not that the item is optional. [x] means evidenced in the checked repo; [~] means partial/open-PR/awaiting review; [ ] means outstanding.

## Shared decisions and common gates

| ID | Deliverable | State / current owner | Blocked by | Blocks |
|---|---|---|---|---|
| U-DEC-01 | Approve ElectroCo v2 wire field names, signature/canonicalization/key rules and rounding | [ ] Team/instructor; proposal in `../docs/biller-contract-proposals.md` | Brief omits details | Y-ELE-02 |
| U-DEC-02 | Approve TopUpNet callback schema, authentication and duplicate event identifier | [ ] Team, Joy, Andrew; proposal in `../docs/biller-contract-proposals.md` | Brief omits wire/security details | Y-CB-01, J-CB-01, A-EVT-01 |
| U-DEC-03 | Decide FR-27 refund semantics, full/partial scope and cross-module owner | [ ] Team/instructor; proposal in `../docs/biller-contract-proposals.md` | Completed is final in §2.5; FR-27 is Could | R-REF-01, J-REF-01 |
| U-DEC-04 | Agree admin authorization identity and audit correlation convention | [~] Andrew's ADR-005 proposes trusted `X-Actor-Id`/`X-Actor-Role` headers; pending team review. They enforce roles but do not authenticate callers | Team review of ADR-005; catalog currently uses caller-supplied `X-Admin-Id` attribution | Y-ADM-01 role enforcement; A-SUP-01, A-AUD-01 |
| U-TEST-01 | Assign end-to-end API/database test ownership and test environment | [~] Yehia's catalog Testcontainers test is in PR #16; team still must confirm cross-module owner/environment | Cross-module behavior and final test ownership | R-INT-01, J-INT-01, Y-INT-01, A-INT-01; final acceptance |
| U-INT-01 | Run the complete in-container API/database acceptance journey | [ ] Owner unassigned | Complete registration/top-up/inquiry/pay path and Compose setup | Y-JOURNEY-01, U-CLEAN-01 |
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
| R-INT-01 | Wallet API/database integration evidence | [ ] Owner/evidence to confirm under U-TEST-01 | R-WAL-01, R-WAL-02; U-TEST-01 | J-INT-01, Y-JOURNEY-01, final acceptance |

## Joy — Payment and Fraud

| ID | Deliverable | State / owner | Blocked by | Blocks |
|---|---|---|---|---|
| J-PAY-01 | Inquiry, payment persistence/idempotency, state machine, hold/charge/release, limits and fraud (FR-8–13, 18–19) | [x] Baseline merged in PR #13; bill-amount fix merged in PR #21 (`d6d00ba`) | R-WAL-02, R-FEE-01, catalog ids | Y-BRIDGE-01, Y-JOURNEY-01 |
| J-PAY-02 | Unknown retry/query-status at 1/5/15 minutes; no re-submit of ambiguous payment | [~] Retry scheduler is merged; it still calls `submitPayment`. PR #23 exposes timed `queryStatus` on the payment port; Joy's retry worker must switch to it. PR #23 CI #49311126978 passed at rebased head `d4b599a` | Y-BRIDGE-01 (PR #23 review/merge pending) | Hard case #2; Y-JOURNEY-01 |
| J-CB-01 | Idempotent API for applying verified TopUpNet callback to payment state | [ ] U-DEC-02 then Joy implementation | U-DEC-02; Y-CB-01 | Hard case #6; A-EVT-01 |
| J-REF-01 | Payment-side approved completed-payment refund workflow, keeping Completed final | [ ] U-DEC-03 and owner agreement | U-DEC-03; R-REF-01 | Final refund journey |
| J-INT-01 | Payment API/database integration journey/tests | [ ] U-TEST-01; owner TBD | R-WAL-01/02, Y-BRIDGE-01, adapters | Final acceptance |
| J-OPENAPI-01 | OpenAPI reflects all REST endpoints; minimum 20 | [~] Springdoc and current endpoints exist; inventory/20 target unverified | Y-ADM-01, Y-CB-01, Andrew endpoints, Roaa endpoints | U-CLEAN-01, final API acceptance |
| J-TDD-01 | TDD evidence for payment state machine | [ ] Red/green/cleanup proof absent per current tracker | J-PAY-01 | TDD delivery gate |
| J-PAT-01 | State and Chain of Responsibility pattern notes | [x] Merged PR #13 docs | J-PAY-01 | Pattern documentation gate |

## Yehia — Catalog and Biller Integration

| ID | Deliverable | State / owner | Blocked by | Blocks |
|---|---|---|---|---|
| Y-CAT-01 | Active biller list with UUIDs, services and required fields (FR-7) | [~] Existing active list/services are merged; PR #23 adds biller/service UUIDs and tests; CI #49311126978 passed at `d4b599a`, pending review/merge | R-WAL-01 migration/catalog tables | J-PAY-01, Y-BRIDGE-01, frontend |
| Y-PAT-01 | Adapter and Factory note with critique, code map and limitations | [x] Merged in PR #15 (`../docs/design/patterns/adapter-factory-pattern.md`); PR #23 updates status/limitations | Current ElectroCo v1 files | Documentation gate |
| Y-ADM-01 | Admin add/edit/disable billers/services/input fields with reason audit (FR-6) | [~] PR #16 adds CRUD/API tests at `8eda47e`; rebase CI #49309459490 passed. Earlier reviews were dismissed after the branch update; fresh peer review is required. `X-Admin-Id` is attribution only | U-DEC-04 for production auth; catalog schema exists | Hard case #8; OpenAPI inventory; frontend admin |
| Y-INT-01 | API/database test setup and catalog admin DB integration evidence | [~] PostgreSQL Testcontainers test is in PR #16; rebase CI #49309459490 passed. Cross-module ownership/evidence remains under U-TEST-01 | Docker-capable runner; U-TEST-01 review | R-INT-01, J-INT-01, final acceptance |
| Y-BRIDGE-01 | Bridge catalog UUID and current payment ports to `BillerGatewayFactory`, inquiry/pay/status; persist customer input and safe validation | [~] Rebased bridge head `d4b599a` is in PR #23 on PR #16; CI #49311126978 passed. PR review remains pending. Joy's retry worker still must call query status | J-PAY-01, Y-CAT-01, R-WAL-02 | AquaCo/TopUpNet routing, ElectroCo live journey, hard cases #2/#3/#8 |
| Y-ELE-01 | ElectroCo v1 adapter/timeout/mock and settlement CSV endpoint | [~] Adapter/timeout/mock merged in PR #12; settlement endpoint from PR #22 is included in PR #16 at `8eda47e`, still unmerged on main | Y-BRIDGE-01 for actual payment use; Andrew's settlement contract (merged PR #18) | Y-JOURNEY-01, hard case #2, A-REC-01 demo |
| Y-SETTLE-01 | Add the agreed daily settlement CSV endpoint and configurable discrepancy rows to available biller mocks (FR-26 demo) | [~] ElectroCo endpoint and 4 Python tests from PR #22 are carried in PR #16 at `8eda47e`; CI #49309459490 passed. AquaCo/TopUpNet conformance awaits their mocks | Andrew's merged settlement contract; Y-AQUA-01 and Y-TOP-01 for those mocks | A-REC-01 end-to-end demo; reconciliation mock coverage |
| Y-FAIL-01 | Resolve biller display names by UUID and map provider errors to stable, customer-safe codes (FR-22) | [~] Name lookup and initial ElectroCo taxonomy/mapping from PR #22 are carried in PR #16; Payment API/persistence propagation is in PR #23. Both remain unmerged on main; Andrew review and AquaCo/TopUpNet mappings remain | Catalog UUID; provider error contracts; Andrew review of the code set | A-NOT-01 clear SMS names/reasons; Y-AQUA-01, Y-TOP-01 |
| Y-AQUA-01 | AquaCo XML adapter/mock, explicit errors/refusal above bill and 2–4s response (hard case #3) | [ ] Next adapter PR | Agree proposal `../docs/biller-contract-proposals.md`; Y-BRIDGE-01 | J-PAY-01 failure release, A-NOT-01 SMS behavior, three-biller acceptance |
| Y-CB-01 | TopUpNet async adapter/mock and callback endpoint with authentication, duplicate detection (FR-14, hard case #6) | [ ] Contract proposal in PR1; implementation waits on U-DEC-02 and Joy op | U-DEC-02, J-CB-01, Andrew audit/event contract | Hard case #6, FR-15 |
| Y-TOP-01 | TopUpNet initial payment request/accepted response adapter | [ ] Adapter PR | Y-BRIDGE-01; TopUpNet protocol proposal | Y-CB-01, FR-15 |
| Y-ELE-02 | ElectroCo v2 changed fields, piaster conversion, signatures; exact changed file report | [ ] Retains unassigned origin ID U-DEC-01; current owner Yehia per user | U-DEC-01 | Change-request acceptance |
| Y-RES-01 | Prove one unavailable biller does not interrupt other biller flow | [ ] | Y-BRIDGE-01, Y-AQUA-01, Y-TOP-01 | Resilience acceptance |
| Y-JOURNEY-01 | Complete register/top-up/inquire/pay with ElectroCo, API+DB tests | [ ] Bridge is in PR #23; end-to-end run still needs Joy's status-query retry change and test ownership confirmation | R-WAL-01–03, J-PAY-01, J-PAY-02, Y-BRIDGE-01, Y-ELE-01, U-TEST-01 | U-CLEAN-01, demo |
| Y-TDD-01 | ElectroCo adapter/timeout red/green/cleanup evidence | [ ] Verify current PR #12 git history; not established by checklist evidence | Y-ELE-01 | TDD delivery gate |

## Andrew — Events, Notifications, Reconciliation, Audit and Support/Admin

| ID | Deliverable | State / owner | Blocked by | Blocks |
|---|---|---|---|---|
| A-EVT-01 | Event names/payloads and payment lifecycle event publication | [~] Event contract and ADR-004 merged in PR #19; payment publisher and consumers are not implemented | J-PAY-01; callback event decision U-DEC-02 | A-NOT-01, R-FEE-02, reconciliation |
| A-NOT-01 | SMS/email/push stubs, retry and undelivered status (FR-22/23, hard case #5) | [ ] | A-EVT-01; AquaCo reason mapping Y-AQUA-01 | Hard case #5, demo |
| A-BROKER-01 | Broker in Compose and Notification/Reconciliation consumption | [~] RabbitMQ container and health check merged in PR #20; event publishers/consumers, retries and dead-letter handling remain | A-EVT-01; consumer implementation | A-NOT-01, A-REC-01 |
| A-AUD-01 | Audit every money movement and admin action with actor/time/reason (FR-25) | [~] Ledger entries and catalog admin audit exist in separate modules/PRs; end-to-end completeness and role enforcement remain | U-DEC-04 team review; Y-ADM-01; module audit conventions | Y-CB-01, support evidence, final audit acceptance |
| A-CB-01 | Confirm callback duplicate audit/event convention | [ ] | U-DEC-02; A-EVT-01/A-AUD-01 | Y-CB-01, hard case #6 |
| A-SUP-01 | Support payment search/history, block/unblock, runtime fee/limit config, daily totals (FR-20/21/24/28) | [ ] | J-PAY-01; authorization U-DEC-04 | OpenAPI and admin acceptance |
| A-REC-01 | Night settlement reconciliation and discrepancy report (FR-26, hard case #7) | [~] Settlement CSV contract merged in PR #18; ElectroCo mock endpoint is in PR #22; reconciliation worker/report not evidenced | Settlement contract (PR #18); A-EVT-01 or agreed database source; PR #22 | Hard case #7 |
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

## Proposed PR sequence (stacked open PRs)

1. **Catalog admin and integration foundation**: PR #16 contains Y-ADM-01/Y-INT-01 plus PR #22's settlement/failure-code work and is rebased on latest main at `8eda47e`; CI #49309459490 passed. Earlier reviews were dismissed after the branch update, so fresh peer review is required. PR #22 is closed as merged into PR #16, not main. PR #16 must be reviewed and merged before #23.
2. **Payment/catalog bridge**: PR #23 is rebased on PR #16; CI #49311126978 passed at `d4b599a`, and no teammate review has been submitted. Joy still owns the J-PAY-02 retry change to query status instead of resubmitting. Merge #23 after #16 and after teammate review passes.
3. **AquaCo and TopUpNet adapters**: proceed after the respective XML/callback contracts are approved; TopUpNet callback also requires Joy's state-update operation and Andrew's audit/event convention. The proposals remain unapproved; hard cases #3/#6/#8 remain open.
4. **ElectroCo v2**: Y-ELE-02 only after U-DEC-01 is team-approved and recorded; add isolation test and changed-file report.
5. **FR-27 refund**: R-REF-01/J-REF-01 only after U-DEC-03 and cross-owner agreement. This does not block catalog or adapter work.

An item listed in an open PR remains pending review/merge. Refresh dependencies after each PR update and after CI/review checks.
