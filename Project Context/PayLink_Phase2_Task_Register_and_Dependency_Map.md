# Phase 2 Task Register and Dependency Map

Status snapshot: **2026-12-15 (Africa/Cairo)**. `main` is `65a3f39`, including PR #26. [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27) merged main at `752e88f` and remains open. Its review fixes validate AquaCo transaction references and TopUpNet HTTP 202 responses, and distinguish transport failures from invalid JSON. Focused local tests pass; CI for the fixes is pending. The implementation remains unmerged. IDs are stable task references: R Roaa, J Joy, Y Yehia, A Andrew, U previously unassigned. Tasks formerly unassigned retain their U-ID; current owner is recorded separately.

Every task states its direct prerequisites and the tasks it enables. “None identified” means no explicit dependency is recorded, not that the item is optional. [x] means evidenced in the checked repo; [~] means partial/open-PR/awaiting review; [ ] means outstanding.

## Shared decisions and common gates

| ID | Deliverable | State / current owner | Blocked by | Blocks |
|---|---|---|---|---|
| U-DEC-01 | Approve ElectroCo v2 wire field names, signature/canonicalization/key rules and rounding | [ ] Team/instructor; proposal in `../docs/biller-contract-proposals.md` | Brief omits details | Y-ELE-02 |
| U-DEC-02 | Approve TopUpNet callback schema, authentication and duplicate event identifier | [~] Yehia adopted the mock proposal for implementation on 2026-12-14; team/Joy/Andrew ratification remains open | Brief omits wire/security details; owners must agree payment update and audit/event integration | Y-CB-01, J-CB-01, A-CB-01 |
| U-DEC-03 | Decide FR-27 refund semantics, full/partial scope and cross-module owner | [ ] Team/instructor; proposal in `../docs/biller-contract-proposals.md` | Completed is final in §2.5; FR-27 is Could | R-REF-01, J-REF-01 |
| U-DEC-04 | Agree admin authorization identity and audit correlation convention | [~] Andrew's ADR-005 proposes trusted `X-Actor-Id`/`X-Actor-Role` headers; pending team review. They enforce roles but do not authenticate callers | Team review of ADR-005; catalog currently uses caller-supplied `X-Admin-Id` attribution | Y-ADM-01 role enforcement; A-SUP-01, A-AUD-01 |
| U-TEST-01 | Assign end-to-end API/database test ownership and test environment | [~] Yehia took the journey slice per user request; the test and Compose runner are in [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27), whose CI #49345064614 passed; broader shared ownership still needs confirmation | Shared environment/acceptance ownership beyond the biller journey | R-INT-01, J-INT-01, Y-INT-01, A-INT-01; final acceptance |
| U-INT-01 | Run the complete in-container API/database acceptance journey | [~] Yehia owns this slice; H2/API test and Compose runner are in [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); CI #49345064614 passed the in-container journey, but work remains unmerged | Complete registration/top-up/inquiry/pay path and Docker-capable CI run | Y-JOURNEY-01, U-CLEAN-01 |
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
| J-PAY-02 | Unknown retry/query-status at 1/5/15 minutes; no re-submit of ambiguous payment | [~] Retry scheduler is merged; it still calls `submitPayment`. PR #23 exposed timed `queryStatus`, now merged to main at `1c91e64`; Joy's worker change remains outstanding | Y-BRIDGE-01 (now merged) | Hard case #2; timeout/retry acceptance |
| J-CB-01 | Idempotent API for applying verified TopUpNet callback to payment state | [ ] U-DEC-02 then Joy implementation | U-DEC-02; Y-CB-01 | Hard case #6; A-EVT-01 |
| J-REF-01 | Payment-side approved completed-payment refund workflow, keeping Completed final | [ ] U-DEC-03 and owner agreement | U-DEC-03; R-REF-01 | Final refund journey |
| J-INT-01 | Payment API/database integration journey/tests | [ ] U-TEST-01; owner TBD | R-WAL-01/02, Y-BRIDGE-01, adapters | Final acceptance |
| J-OPENAPI-01 | OpenAPI reflects all REST endpoints; minimum 20 | [~] Springdoc and current endpoints exist; inventory/20 target unverified | Y-ADM-01, Y-CB-01, Andrew endpoints, Roaa endpoints | U-CLEAN-01, final API acceptance |
| J-TDD-01 | TDD evidence for payment state machine | [ ] Red/green/cleanup proof absent per current tracker | J-PAY-01 | TDD delivery gate |
| J-PAT-01 | State and Chain of Responsibility pattern notes | [x] Merged PR #13 docs | J-PAY-01 | Pattern documentation gate |

## Yehia — Catalog and Biller Integration

| ID | Deliverable | State / owner | Blocked by | Blocks |
|---|---|---|---|---|
| Y-CAT-01 | Active biller list with UUIDs, services and required fields (FR-7) | [x] Biller/service UUIDs and tests merged in PR #23 at `1c91e64`; push CI #49321499683 passed | R-WAL-01 migration/catalog tables | J-PAY-01, Y-BRIDGE-01, frontend |
| Y-PAT-01 | Adapter and Factory note with critique, code map and limitations | [x] Merged in PR #15 (`../docs/design/patterns/adapter-factory-pattern.md`); PR #23 updates status/limitations | Current ElectroCo v1 files | Documentation gate |
| Y-ADM-01 | Admin add/edit/disable billers/services/input fields with reason audit (FR-6) | [x] Merged to main in PR #16 at `50c6270`; `X-Admin-Id` remains attribution, not authentication | U-DEC-04 for production auth; catalog schema exists | Hard case #8; OpenAPI inventory; frontend admin |
| Y-INT-01 | API/database test setup and catalog admin DB integration evidence | [x] PostgreSQL Testcontainers test merged in PR #16; CI #49309459490 passed. [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27) changes the fixture to avoid colliding with seeded AquaCo; CI #49345064614 passed the corrected test on `d4f1af3` | Docker-capable runner; U-TEST-01 review | R-INT-01, J-INT-01, final acceptance |
| Y-BRIDGE-01 | Bridge catalog UUID and current payment ports to `BillerGatewayFactory`, inquiry/pay/status; persist customer input and safe validation | [x] Merged in PR #23 at `1c91e64`; push CI #49321499683 passed. Joy's retry worker still needs to use query status | J-PAY-01, Y-CAT-01, R-WAL-02 | AquaCo/TopUpNet routing, ElectroCo live journey, hard cases #2/#3/#8 |
| Y-ELE-01 | ElectroCo v1 adapter/timeout/mock and settlement CSV endpoint | [x] Adapter/timeout/mock merged in PR #12; settlement endpoint from PR #22 merged to main via PR #16 at `50c6270` | Y-BRIDGE-01 for actual payment use; Andrew's settlement contract (merged PR #18) | Y-JOURNEY-01, hard case #2, A-REC-01 demo |
| Y-SETTLE-01 | Add the agreed daily settlement CSV endpoint and configurable discrepancy rows to available biller mocks (FR-26 demo) | [~] ElectroCo endpoint is on main via PR #16; AquaCo/TopUpNet CSV writers and tests are in [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); CI #49345064614 passed, pending merge | Andrew's merged settlement contract; AquaCo/TopUpNet accepted-payment recording | A-REC-01 end-to-end demo; reconciliation mock coverage |
| Y-FAIL-01 | Resolve biller display names by UUID and map provider errors to stable, customer-safe codes (FR-22) | [~] Name lookup, stable codes and payment propagation are merged via PR #16/#23 at `1c91e64`; AquaCo refusal mapping is in [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27), CI #49345064614 passed. Andrew's code-set review remains open | Catalog UUID; provider error contracts; Andrew review of the code set | A-NOT-01 clear SMS names/reasons; AquaCo/TopUpNet mapping |
| Y-AQUA-01 | AquaCo XML adapter/mock, explicit errors/refusal above bill and 2–4s response (hard case #3) | [~] Adapter, safe XML parsing, timeout/error mapping, mock, settlement CSV and tests are in [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); CI #49345064614 passed. Review fix now requires a nonblank TransactionNo for success; focused tests pass, new CI pending. Yehia adopted the mock proposal for implementation; team ratification remains open. No status query was defined, so unresolved outcomes stay UNKNOWN | Follow-up PR review; team ratification of mock contract; Y-BRIDGE-01 (merged) | J-PAY-01 failure release, A-NOT-01 SMS behavior, three-biller acceptance |
| Y-CB-01 | TopUpNet async adapter/mock and callback endpoint with authentication, duplicate detection (FR-14, hard case #6) | [~] Mock accepted flow, callback payload/HMAC sender and duplicate-demo switch are in [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); CI #49345064614 passed. PayLink callback receiver/application still awaits Joy's payment-state operation and Andrew's audit/event convention | U-DEC-02 team ratification; J-CB-01 Joy-owned idempotent payment-state update; A-CB-01 Andrew audit/event agreement | Hard case #6, FR-15 |
| Y-TOP-01 | TopUpNet initial payment request/accepted response adapter | [~] Java adapter and mock `POST /api/payments` are in [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); accepted-response tests and CI #49345064614 passed before review fixes. HTTP 202 is now required and transport failures are classified separately; focused tests pass, new CI pending. Callback state application remains separate | Y-BRIDGE-01 (merged); adopted mock contract; callback completion depends on Y-CB-01/J-CB-01/A-CB-01 | Y-CB-01, FR-15 |
| Y-ELE-02 | ElectroCo v2 changed fields, piaster conversion, signatures; exact changed file report | [ ] Retains unassigned origin ID U-DEC-01; current owner Yehia per user | U-DEC-01 | Change-request acceptance |
| Y-RES-01 | Prove one unavailable biller does not interrupt other biller flow | [ ] | Y-BRIDGE-01, Y-AQUA-01, Y-TOP-01 | Resilience acceptance |
| Y-JOURNEY-01 | Complete register/top-up/inquire/pay with ElectroCo, API+DB tests | [~] H2/API test and Compose journey runner are in [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27); CI #49345064614 passed the register/top-up/inquiry/payment/balance journey. Unmerged pending teammate review; the happy path does not depend on J-PAY-02 retries | R-WAL-01–03, J-PAY-01, Y-BRIDGE-01, Y-ELE-01, U-INT-01 | U-CLEAN-01, demo |
| Y-TDD-01 | ElectroCo adapter/timeout red/green/cleanup evidence | [ ] Not evidenced historically: adapter implementation (`7e41bd8`) and later timeout/test work (`eaf0d9e`) do not show a test-first sequence with separate cleanup evidence. Do not mark complete without a fresh, honest TDD record | Y-ELE-01 | TDD delivery gate |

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
| U-DEC-02 | TopUpNet callback contract decision | [~] Yehia adopted the callback payload/HMAC/idempotency defaults for mock implementation; team/Joy/Andrew ratification remains needed | Brief omits payload/auth/dedup key; Joy's state update and Andrew's audit/event conventions | Y-CB-01, J-CB-01, A-CB-01 |
| U-DEC-03 | FR-27 semantics and owner decision | [ ] Yehia owns decision proposal; team/instructor must accept, with Roaa/Joy coordination | Completed-final rule vs Could refund story | R-REF-01, J-REF-01 |
| U-TEST-01 | Assign and integrate API/database journey harness | [~] Yehia owns the register/top-up/inquire/pay slice per user request; [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27) tests and Compose runner pass CI #49345064614; full shared cross-module test ownership still needs team confirmation | Shared test environment and other modules' acceptance ownership | All integration acceptance IDs |
| U-INT-01 | In-container API/database smoke/acceptance journey | [~] Yehia owns this slice; Compose journey passes CI #49345064614 in [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27), but remains unmerged | Compose journey run on a Docker-capable CI runner | Y-JOURNEY-01, U-CLEAN-01 |
| U-FE-01 | Simple web frontend (not CLI) | [ ] Unassigned | Backend journey/API docs | Demo and product acceptance |
| U-PERF-01 | Sustained 100 payments/second load result | [ ] Unassigned | Complete runnable services | NFR/performance acceptance |
| U-CI-01 | >70% domain coverage report and CI threshold | [ ] Owner unassigned | Coverage configuration and complete tests | CI acceptance |
| U-CLEAN-01 | Independent clean clone/two-command run | [ ] Person unassigned, must be other than author | README, final Compose stack, acceptance journey | Delivery gate |
| U-DEP-01 | Deployment/health/rollback rehearsal | [ ] Roaa per team schedule | Final image/services and environment | Delivery gate |
| U-REPORT-01 | Final report, demo, tag and upload coordination | [ ] Joy assigned PDF assembly; demo/tag/upload ownership partly unassigned | Evidence from all owners and green main | Submission readiness |

## Proposed PR sequence (stacked open PRs)

1. **Catalog admin and integration foundation**: PR #16 and its included PR #22 work are on main.
2. **Payment/catalog bridge**: PR #23 merged to main at `1c91e64`; push CI #49321499683 passed. Joy still owns the J-PAY-02 retry change to query status instead of resubmitting.
3. **AquaCo and TopUpNet follow-up**: adapters/mocks/settlement exports and the ElectroCo journey test/Compose runner are in the current follow-up branch. AquaCo/TopUpNet mock contracts were adopted by Yehia for implementation; team ratification and PR CI remain pending. TopUpNet callback application still needs Joy's state-update operation and Andrew's audit/event convention. Hard case #6 remains open.
4. **ElectroCo v2**: Y-ELE-02 only after U-DEC-01 is team-approved and recorded; add isolation test and changed-file report.
5. **FR-27 refund**: R-REF-01/J-REF-01 only after U-DEC-03 and cross-owner agreement. This does not block catalog or adapter work.

An item listed in an open PR remains pending review/merge. Refresh dependencies after each PR update and after CI/review checks.
