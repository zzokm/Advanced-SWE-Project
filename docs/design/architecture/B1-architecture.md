# B1 - Architecture Design (Draft)

**Owner**: Member B (Joy)  
**Status**: Draft - for team review  
**Style**: Hexagonal modular monolith (Ports & Adapters)  
**Tech stack**: TBD by whole team before implementation; this document is stack-agnostic.

## 1. Architecture Decision

PayLink Phase 1 will be designed as a **hexagonal modular monolith**.

### Why

- **Phase 1 requirement fit**: The brief requires a layered or hexagonal modular monolith in Phase 1.
- **Domain protection**: Business rules (ledger, holds, state transitions, idempotency) stay in the domain/application core, isolated from HTTP, DB, mock billers, and notification providers.
- **Modifiability**: New billers or ElectroCo API v2 changes should affect only Biller Integration adapters/config (brief modifiability target).
- **Phase 2 evolution**: Notifications and Reconciliation can evolve to event-driven/service style by replacing outbound adapters or publishing domain events through a broker, without rewriting domain logic.
- **Testability**: Ports allow mock adapters for unit/integration tests, including the 8 hard cases.

### Trade-offs

- **More upfront structure** than a simple layered CRUD app.
- **Module boundary discipline required**: developers must avoid bypassing ports/public interfaces.
- **Single deployable in Phase 1**: simpler operations, but module scaling is coarse-grained until Phase 2 evolution.

## 2. Module Overview

The system has 6 core modules plus 2 extra modules from the brief.

| Module | Responsibility | Owns Data | Key Ports |
|--------|----------------|-----------|-----------|
| Accounts & Wallet | Customers, agents, verification levels, wallets, ledger entries, holds, top-ups, refunds | customers, agents, wallets, ledger_entries, holds | WalletLedgerPort, AccountQueryPort |
| Biller Catalog | Billers, services, required input fields, min/max amounts, active/disabled | billers, services, biller_input_fields | BillerCatalogPort |
| Payment Processing | Payment lifecycle, idempotency, orchestration of section 2.2 steps | payments, payment_events/idempotency records | PaymentCommandPort, PaymentQueryPort, PaymentEventPort |
| Biller Integration | One adapter per biller, protocol hiding, timeout/retry/callback handling | biller_call_logs, callback receipts (optional) | BillerGatewayPort, BillerCallbackPort |
| Fees & Commissions | Fee calculation (fixed/percentage/tiered/promotion), agent commission | fee_configs, promotions, commissions | FeeCalculationPort, CommissionPort |
| Notifications | SMS/email/push templates, retry, undelivered marking | notification_messages, notification_attempts | NotificationPort, NotificationProviderPort |
| Fraud Checks (extra) | Daily limit, velocity, blocked-account checks as chain of rules | fraud_rules_config, fraud_blocks/velocity counters | FraudCheckPort |
| Reconciliation (extra) | Nightly settlement comparison, difference report | settlement_files, reconciliation_reports, reconciliation_items | ReconciliationPort, SettlementFilePort |

## 3. Hexagonal Structure

```text
                    +-----------------------------+
Inbound adapters    |        Application Core     |    Outbound adapters
------------------> |  Use cases / Orchestration  | ------------------>
REST API / CLI      |  Domain model / Rules       | DB repositories
Callback endpoint   |  Ports (interfaces)         | Biller HTTP/SOAP/Batch adapters
Scheduler/jobs      +-----------------------------+ SMS/Email/Push providers
                                                    File storage/settlement parser
```

- **Inbound adapters**: REST controllers, webhook/callback handlers, schedulers, CLI/admin commands.
- **Application core**: use cases, domain entities/value objects, domain services, state machine, policies.
- **Outbound adapters**: persistence, biller integrations, notification providers, settlement file readers/writers.

## 4. Package / Layout Sketch (Stack-Agnostic)

The final package names will follow the chosen stack, but the logical layout should preserve boundaries:

```text
src/
  app/                          # composition root, DI/wiring, config loading
  modules/
    accounts-wallet/
      api/                      # inbound DTOs/controllers/handlers
      application/              # use cases: RegisterCustomer, TopUpWallet, HoldFunds, PostLedgerEntry
      domain/                   # Customer, Agent, Wallet, LedgerEntry, Hold, VerificationLevel
      ports/
        in/                     # WalletCommandPort, WalletQueryPort
        out/                    # WalletRepositoryPort, LedgerRepositoryPort, ClockPort
      infrastructure/           # DB adapters, mappers
    biller-catalog/
      api/
      application/              # ManageBiller, ListBillers, ValidateBillerInput
      domain/                   # Biller, BillerService, InputField, AmountRange
      ports/in/
      ports/out/
      infrastructure/
    payment-processing/
      api/
      application/              # PayBill, GetPaymentStatus, HandleBillerCallback, RetryUnknownPayment
      domain/                   # Payment, PaymentStateMachine, IdempotencyKey, PaymentEvent
      ports/in/
      ports/out/                # BillerGatewayPort, FraudCheckPort, FeeCalculationPort, NotificationPort
      infrastructure/
    biller-integration/
      application/              # adapter orchestration, timeout/retry policies
      domain/                   # BillerRequest/Response, BillerError, CallbackReceipt
      ports/in/
      ports/out/
      infrastructure/
        electroco/
        aquaco/
        topupnet/
        netco/                  # optional Phase 2/batch
    fees-commissions/
      application/              # CalculateFee, ApplyPromotion, CreditCommission
      domain/                   # FeeStrategy, FixedFee, PercentageFee, TieredFee, Promotion
      ports/in/
      ports/out/
      infrastructure/
    notifications/
      application/              # SendPaymentNotification, RetryFailedNotification
      domain/                   # NotificationMessage, Template, DeliveryStatus
      ports/in/
      ports/out/                # SmsProviderPort, EmailProviderPort, PushProviderPort
      infrastructure/
    fraud-checks/
      application/              # EvaluatePaymentRisk
      domain/                   # FraudRule, VelocityRule, DailyLimitRule, BlockedAccountRule
      ports/in/
      ports/out/
      infrastructure/
    reconciliation/
      application/              # ImportSettlementFile, ReconcilePayments, GenerateReport
      domain/                   # SettlementRecord, ReconciliationDifference, Report
      ports/in/
      ports/out/
      infrastructure/
  shared/
    kernel/                     # Money, Currency, EntityId, DomainEvent, Result/Error types
    observability/              # audit/logging abstractions
```

## 5. Public Interfaces (Logical)

These are logical contracts; exact signatures depend on the chosen stack.

### Accounts & Wallet
- `RegisterCustomer(cmd) -> CustomerId`
- `UpgradeVerification(customerId, level) -> void`
- `GetWalletSummary(customerId) -> {available, held, currency}`
- `ListTransactions(customerId, filter) -> LedgerEntry[]`
- `TopUpWallet(customerId, amount, source, idempotencyKey) -> TopUpResult`
- `HoldFunds(walletId, amount, paymentId, idempotencyKey) -> HoldId`
- `ReleaseHold(holdId, reason) -> void`
- `CaptureHold(holdId, ledgerRefs) -> void`
- `PostRefund(paymentId, amount, reason) -> RefundResult` — only for reversing an already `COMPLETED`/captured charge (FR-27); never combine with `ReleaseHold` for the same payment

**Invariant**: no direct balance overwrite; all balance changes are ledger entries; `available + held` consistency enforced transactionally. A failed payment is resolved by `ReleaseHold` (`HOLD_RELEASED`) alone; a second `REFUND_CREDIT` would double-credit the wallet.

### Biller Catalog
- `CreateOrUpdateBiller(cmd) -> BillerId`
- `DisableBiller(billerId) -> void`
- `ListBillers(activeOnly?) -> BillerSummary[]`
- `GetBillerService(serviceId) -> ServiceDetails`
- `ValidateInquiryInput(serviceId, input) -> ValidationResult`

### Payment Processing
- `InitiatePayment(cmd, idempotencyKey) -> PaymentResult`
- `GetPayment(paymentId/reference) -> PaymentDetails`
- `SearchPayments(filter) -> PaymentSummary[]` (support)
- `HandleBillerCallback(provider, payload, dedupeKey) -> Ack`
- `RetryUnknownPayments(now) -> RetryBatchResult`

**Invariant**: payment state transitions only through section 2.5 state machine; idempotent initiation.

### Biller Integration
- `InquireBill(biller, input) -> BillInquiryResult`
- `SubmitPayment(biller, paymentRef, amount, input) -> BillerPaymentResult`
- `ParseCallback(provider, payload) -> NormalizedCallback`
- `QueryPaymentStatus(biller, paymentRef) -> BillerStatus`

### Fees & Commissions
- `CalculateFee(serviceType, amount, atTime) -> FeeBreakdown`
- `CalculateCommission(feeAmount, agentId) -> CommissionBreakdown`
- `UpdateFeeConfig(cmd) -> void` (admin, no redeploy)

### Notifications
- `Notify(event, recipient, templateKey, payload) -> NotificationId`
- `RetryPending(now) -> RetryResult`
- `MarkUndelivered(notificationId) -> void`

### Fraud Checks
- `EvaluatePayment(ctx) -> FraudDecision{allow|block, reason}`
- Rules: daily limit, velocity, blocked account; extensible chain.

### Reconciliation
- `ImportSettlement(biller, file) -> SettlementImportId`
- `Reconcile(importId/date) -> ReconciliationReport`
- `GetReport(reportId) -> ReportDetails`

## 6. Key Flow Mapping (Section 2.2)

| Step | Primary module | Notes |
|------|----------------|-------|
| 1. Login and limits | Accounts & Wallet / Fraud Checks | Identity, verification level, daily limit context |
| 2. Bill inquiry | Biller Catalog + Biller Integration | Validate input, call biller adapter, return amount |
| 3. Fee and total | Fees & Commissions | Config-driven fee; promotion by date/biller |
| 4. Fraud checks | Fraud Checks | Chain: blocked, daily limit, velocity |
| 5. Hold money | Accounts & Wallet | Create hold + ledger entries transactionally |
| 6. Call biller | Payment Processing + Biller Integration | Unique payment reference; timeout handling |
| 7. Confirmation | Payment Processing + Accounts & Wallet + Fees & Commissions | Capture hold, charge, fee income, commission on completion |
| 8. Receipt | Notifications | SMS + push; retries on failure |
| 9. Night reconciliation | Reconciliation | Compare settlement file to local records; flag differences |

## 7. Cross-Cutting Rules

- **Ledger**: append-only ledger entries; balances derived by query/projection; never update balance field as source of truth.
- **Money type**: decimal/fixed-point only; currency EGP; rounding rules centralized.
- **Idempotency**: store idempotency key + request hash + result for payment initiation and callbacks.
- **State machine**: all payment transitions validated against section 2.5 table.
- **Audit**: every money movement and admin action writes audit log with who/when/why.
- **Configuration**: limits, fees, promotions, timeout/retry counts in config/store, not hardcoded.
- **Observability**: correlation/payment reference ID propagated across modules and adapter calls.
- **DIP / module boundaries**: modules depend on ports/interfaces and domain events, not other modules' concrete domain classes or infrastructure. Cross-module references use IDs/value objects where possible; synchronous integration goes through inbound/outbound ports, and side effects (notifications, audit, reconciliation triggers) prefer domain events.

## 8. Phase 2 Evolution Note

This design intentionally isolates volatile integrations:
- **ElectroCo v2**: new adapter/versioned mapper in `biller-integration/infrastructure/electroco`; domain/payment flow unchanged.
- **Notifications/Reconciliation evolution**: introduce domain events and broker adapters; keep application ports stable where possible.
- **ADRs**: Phase 2 should record architecture style, module communication, and data ownership decisions.

## 9. Phase 2 Decision Records

The three decisions are recorded in `docs/adr/`: ADR-001 (hexagonal modular monolith), ADR-002 (synchronous ports on the payment path, events for side effects) and ADR-003 (one schema, one owner per table). The supporting performance, availability and modifiability analysis is in `docs/design/quality-analysis.md`.
