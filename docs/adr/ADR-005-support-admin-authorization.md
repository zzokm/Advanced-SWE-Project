# ADR-005: Support and admin authorization

| Field | Value |
|---|---|
| Status | Accepted by team (Option A) |
| Date | 2026-12-16 |
| Owner | Member D (Andrew), Support/Admin, Audit and configuration |
| Related | FR-20, FR-21, FR-24, FR-25, FR-26, FR-28; `D5-user-stories.md`; ADR-002 |

## Context

The acceptance criteria require role checks. For example, FR-20 says a user without the Support or Admin role is denied, and FR-28 says a user without the Admin role is denied. FR-25 requires every admin action to record who did it, when and why.

The code has no authorization today. Customer endpoints take identifiers in the request body. Without a defined way for a caller to identify itself, the Support and Admin endpoints cannot enforce their criteria, and audit records have no actor.

## Options considered

### Option A - Trusted request headers (chosen)

- **Pros**: very little code; easy to test; does not change existing customer and agent endpoints or their tests; the actor reaches the audit log directly.
- **Cons**: not real authentication, because any caller can set a header.

### Option B - Spring Security with HTTP Basic and stored users

- **Pros**: real authentication; roles built in.
- **Cons**: every existing endpoint and test would need credentials; user storage and password handling must be built; high risk for the time left.

### Option C - JWT

- **Pros**: closest to a production system.
- **Cons**: the most work (token issuing, signing keys, expiry); out of proportion to the brief, where marks are for the backend flows.

## Decision

Use **trusted request headers** (Option A).

1. Requests to protected endpoints carry `X-Actor-Id` (who is calling) and `X-Actor-Role` (`CUSTOMER`, `AGENT`, `SUPPORT` or `ADMIN`). The actor ID is a string, matching `audit_log.actor_id` (`VARCHAR(100)`).
2. Only the Support and Admin endpoints enforce roles. Existing customer and agent endpoints are unchanged.
3. Enforcement uses an annotation such as `@RequiresRole(SUPPORT, ADMIN)` on controller methods, checked by one interceptor in `com.paylink.config`. A missing or invalid header returns `401`. A valid header with a role that is not allowed returns `403`.
4. Roles per endpoint, from the acceptance criteria:

| Endpoint | Roles |
|---|---|
| FR-20 payment search; FR-21 block and unblock | `SUPPORT`, `ADMIN` |
| FR-26 reconciliation reports and manual import | `SUPPORT`, `ADMIN` |
| FR-28 daily totals | `ADMIN` |
| FR-24 fee and limit editing | `ADMIN` |

5. Audit uses the existing `audit_log` table without a schema change: `actor_type` receives the role, `actor_id` receives the header value, and `reason` comes from the request body. A block or unblock without a reason is rejected (FR-21). The audit record is written in the same database transaction as the action (C5).
6. Limitation: this checks roles, it does not authenticate callers. The final report must state this and note that a production system would use JWT or OIDC.

## Consequences

- Positive: the role criteria of FR-20, FR-21, FR-24, FR-26 and FR-28 can be tested; every admin action has an actor in the audit log; no change for other members' endpoints.
- Negative: the trust boundary is the header, so these endpoints must not be exposed outside the local deployment.
- Other modules may reuse the annotation. For example, the FR-6 catalog admin endpoints (`BillerAdminController`) and verification admin endpoints (`VerificationController`) currently read `X-Admin-Id` directly and may adopt `@RequiresRole(Role.ADMIN)` + `ActorContext` when their owners align their tests.

## Links

- `docs/requirements/D5-user-stories.md`
- `docs/requirements/C6-user-stories-fees-fraud-config.md`
- `docs/adr/ADR-004-event-broker.md`
