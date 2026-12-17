# PayLink Phase 2 Report — Member D Contribution (Andrew Remon)

**Scope:** Notifications, Reconciliation, Audit, Support/Admin, Event Broker, and Cross-Module Integration (`A-EVT-01`, `A-NOT-01`, `A-BROKER-01`, `A-AUD-01`, `A-CB-01`, `A-SUP-01`, `A-REC-01`, `A-INT-01`, `A-TDD-01`, `UA-CI-01`, `UA-DEC-04`, `UA-INT-01`).

---

## 1. Architecture Evolution & Decisions

PayLink evolved from synchronous in-process calls to an event-driven architecture for asynchronous side effects while keeping the core payment and ledger path transactional:

```text
  PaymentService / SettlementImportService
        │  (after DB transaction commits)
        ▼
  RabbitEventPublisher ──► RabbitMQ Exchange (paylink.events)
                                 ├──► notifications queue ──► PaymentEventListener ──► NotificationDeliveryService (3 retries -> UNDELIVERED / DLQ)
                                 └──► reconciliation queue ─► SettlementReceivedListener ─► ReconciliationService (DB comparison + Report)
```

- **Event Broker ([`ADR-004`](../adr/ADR-004-event-broker.md)):** Chose **RabbitMQ** (over Kafka and a PostgreSQL transactional outbox) running in `docker-compose.yml` with a health check. Per-message acknowledgements, durable queues, and dead-letter queues fit bounded notification retries and reconciliation decoupling without Kafka's operational weight. Audit **never** uses the broker: it writes inside the caller's database transaction so a broker failure cannot drop an audit record.
- **Support & Admin Authorization ([`ADR-005`](../adr/ADR-005-support-admin-authorization.md)):** Team-accepted Option A (**trusted request headers** `X-Actor-Id` and `X-Actor-Role`) enforced by `@RequiresRole` and `RoleCheckInterceptor` (`401` on missing/invalid headers, `403` on unauthorized role). Actors flow through `ActorContext` directly into `audit_log`.

---

## 2. Observer Pattern Note (Payment Events → Notifications)

- **Real problem:** When a payment completes or fails, PayLink must send SMS, push, and email notifications (FR-22) and retry failed deliveries (FR-23). Payment must stay decoupled from notification channels, and a provider outage must never block or fail a payment (hard case #5). Reconciliation also observes domain events asynchronously.
- **Before (illustrative draft, never committed):**
  ```java
  payment.complete();
  smsProvider.send(customer.phone(), "Payment " + reference + " completed");
  pushProvider.send(customer.id(), "Payment completed");
  emailProvider.send(customer.email(), "Payment " + reference + " completed");
  ```
  This coupled `PaymentService` to every provider, risked holding up payments on slow channels, and mixed retry rules into payment logic.
- **AI prompt & answer:** Prompted a Java/Spring architect to design an Observer flow on RabbitMQ where Payment announces outcomes after commit, consumers are idempotent, and Notifications handles 3 retries before marking `UNDELIVERED`. The AI proposed `EventPublisher` publishing `payment.completed` and `payment.failed` to a RabbitMQ exchange, with a listener routing to channel-specific adapters and retry logic in Notifications.
- **Critique (rewritten):**
  - *What worked:* Separating publication behind `EventPublisher` and deferring RabbitMQ sends until after transaction commit (`TransactionSynchronization.afterCommit`) inside `RabbitEventPublisher` guarantees no caller can publish uncommitted state. Adding a unique constraint on `(payment_id, event_name, channel)` makes the observer idempotent under at-least-once broker delivery.
  - *What fell short:* First, if RabbitMQ is unreachable *after* the database commit, the event is logged and dropped rather than queued locally; this is acceptable here because reconciliation reads from the database (`ADR-002`/`ADR-004`). Second, retries block the RabbitMQ consumer thread instead of using delayed retry queues, which caps throughput under prolonged outages. Third, the initial draft left recipient/biller lookups as stubs; these were later replaced by `CustomerRecipientContactAdapter` and `CatalogBillerNameAdapter`.
- **Final code & folder mapping:**
  - *Subject side (`com.paylink.common.events`, `com.paylink.common.events.rabbit`):* `EventPublisher`, `RabbitEventPublisher`, `RabbitEventConfig`.
  - *Observer side (`com.paylink.notifications.messaging`, `.api`, `.service`):* `PaymentEventListener` (routes `payment.completed` / `payment.failed` to `NotificationPort`), `PaymentNotificationService`, `NotificationDeliveryService`.

---

## 3. Hard Cases & TDD Evidence

- **Hard case #5 (SMS/notification provider down — FR-22/23):**
  - *Evidence:* `NotificationRetryTest` and `PaymentNotificationRecoveryTest` (plus `PaymentEventsAuditIntegrationTest.notificationProviderFailureExhaustsRetriesAndMarksUndelivered`). When a provider fails, `NotificationDeliveryService` retries up to 3 times (4 total attempts) and records `UNDELIVERED` with the failure reason while the payment remains `COMPLETED`.
- **Hard case #7 (Nightly settlement lists a `Failed` payment — FR-26):**
  - *Evidence:* `ReconciliationServiceTest.failedButListedIsFlaggedAndLeftUnchanged` (unit/JPA) and `ReconciliationPaymentIntegrationTest` (cross-module integration). PayLink flags the item as `FAILED_BUT_LISTED` for support review and **never** alters the `FAILED` payment state automatically (`verifyNoInteractions(resolution)`).
  - *Sample discrepancy report (`GET /api/v1/reconciliation/reports/{reportId}`):*
    ```json
    {
      "summary": {
        "reportId": "7f3c9c1a-4b2e-4f10-9a11-2e5b7d8e1001",
        "settlementId": "1a2b3c4d-5e6f-4789-abcd-000000000001",
        "billerCode": "ELECTROCO",
        "settlementDate": "2026-12-16",
        "matchedCount": 0,
        "differenceCount": 1,
        "createdAt": "2026-12-16T23:05:00Z"
      },
      "items": [
        {
          "paymentReference": "PAY-1",
          "paymentId": "9c8b7a65-4321-4000-8000-111111111111",
          "outcome": "FAILED_BUT_LISTED",
          "expectedAmount": "350.00",
          "listedAmount": "350.00",
          "detail": "PayLink has this payment as failed but the biller received it. Not changed automatically: support must review."
        }
      ]
    }
    ```
- **TDD evidence (`A-TDD-01`, notification retry):** Recorded in [`docs/testing/notification-retry-tdd-evidence.md`](../testing/notification-retry-tdd-evidence.md) on `main`:
  1. **Red (`d58fdf5`):** Added failing `NotificationRetryTest` asserting 3 retries (4 attempts) and `UNDELIVERED` status.
  2. **Green (`9b341e9`):** Implemented the retry loop and `UNDELIVERED` transition in `NotificationDeliveryService`.
  3. **Cleanup (`a414bd8`):** Refactored attempt and retry handling in `NotificationDeliveryService`.

---

## 4. Support, Admin, Reconciliation & Audit Endpoints

| Endpoint | Role (`ADR-005`) | Purpose |
|---|---|---|
| `GET /api/v1/support/payments/{reference}` | `SUPPORT`, `ADMIN` | Payment lookup with transition history, biller calls, and audit trail (FR-20) |
| `POST /api/v1/support/customers/{customerId}/block` & `/unblock` | `SUPPORT`, `ADMIN` | Block/unblock account with mandatory reason and audit entry (FR-21) |
| `GET /api/v1/admin/reports/daily-totals?date=` | `ADMIN` | Daily completed count/amount, fees earned, commissions paid, failures per biller (FR-28) |
| `GET /api/v1/admin/config` & `PUT /api/v1/admin/config/{key}` | `ADMIN` | Inspect and update runtime fee/limit configuration with audit trail (FR-24) |
| `POST /api/v1/reconciliation/settlements/{billerCode}/{date}` | `SUPPORT`, `ADMIN` | Import settlement CSV (`202 Accepted`, triggers `settlement.received` event) (FR-26) |
| `GET /api/v1/reconciliation/reports` & `/reports/{reportId}` | `SUPPORT`, `ADMIN` | List reconciliation summaries and read discrepancy details (FR-26) |
| `GET /api/v1/admin/audit` *(on `feature/phase2-audit-completion`)* | `ADMIN` | Search `audit_log` by `entityId`, `entityType`, `actorId`, `from`, `to` (FR-25) |

---

## 5. Audit Coverage (FR-25)

All audit records are append-only rows in `audit_log` (`actor_type`, `actor_id`, `action`, `entity_type`, `entity_id`, `reason`, `metadata`, `created_at`) written inside the same database transaction via `AuditPort` / `AuditService`:
- **Money movements:** Payment lifecycle (`PaymentService`), TopUpNet callbacks (`TopUpNetCallbackAuditService`), and wallet ledger movements (`WalletService`: `WALLET_TOP_UP`, `WALLET_COMMISSION_CREDIT`, `WALLET_FEE_INCOME`, `WALLET_HOLD_CREATED`, `WALLET_HOLD_RELEASED`, `WALLET_HOLD_CAPTURED` — skipping idempotent replays).
- **Admin & Support actions:** Account block/unblock (`AccountBlockService`), runtime config updates (`RuntimeConfigService`), reconciliation imports and `UNKNOWN` resolutions (`SettlementImportService`, `ReconciliationService`), biller catalog CRUD (`BillerAdministrationService`), and customer verification approve/reject (`VerificationService`).

---

## 6. AI-Use Critique (Fixed / Rejected Examples from `docs/prompt-log.md`)

1. **Cross-module adapter wiring & H2 schema assumptions (2026-12-16):** When wiring `CrossModuleAdaptersIntegrationTest` and `PaymentEventsAuditIntegrationTest`, the initial AI-generated code called a protected `PaymentEntity` constructor, passed `PaymentCommand` arguments in the wrong order, and queried the `billers` table in H2 without Flyway (`BadSqlGrammarException`). *Fix:* Rejected the direct entity construction, switched to `PaymentRepositoryPort` with `Payment`, corrected the `PaymentCommand` signature, and added H2-safe catalog lookup fallbacks.
2. **CI `PaymentConfiguration` wiring after PR #41 merge (2026-12-17):** After merging `PR #41`, `main` CI failed compilation because `PaymentConfiguration` passed `(transitions, audit)` instead of `(audit, transitions)` to `PaymentService`, and earlier merges left conflict markers in trackers. *Fix:* Swapped the constructor arguments on `fix/ci-payment-configuration-wiring` (`PR #45`), cleaned the conflict markers, and verified `spotless:check` and compile/test passes.

---

## 7. Known Limitations

- **Broker failure after DB commit:** If RabbitMQ fails after PostgreSQL commits a payment, the event is logged and lost (`ADR-004`). Reconciliation still catches discrepancies from the database.
- **Consumer-thread retries:** `NotificationDeliveryService` sleeps between the 3 retry attempts on the RabbitMQ consumer thread rather than using delayed dead-letter/retry queues.
- **Trusted header authorization (`ADR-005`):** `X-Actor-Id` and `X-Actor-Role` enforce role checks and populate `audit_log`, but do not cryptographically authenticate callers; production would replace this with JWT/OIDC.
- **Runtime config propagation:** In the Dec 16 checklist/integration baseline, runtime config keys (`AdminConfigController`) were persisted and audited, but not yet wired into live `Fees` / `Payment` policy evaluation (later addressed via `RuntimeConfigPropagationTest`).
