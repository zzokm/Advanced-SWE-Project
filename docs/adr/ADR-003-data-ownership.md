# ADR-003: Data ownership

| Field | Value |
|---|---|
| Status | Accepted |
| Date | 2026-12-10 |
| Owner | Member B (Joy), Architecture Lead |
| Related | ADR-001, ADR-002, ER diagram `D3-er-diagram.puml` |

## Context

PayLink uses one PostgreSQL database and one Flyway migration history. Several modules need the same identifiers: a payment references a customer, wallet, biller and service; a ledger entry references a wallet and optionally a payment and a hold.

Without an explicit ownership rule, every module starts reading and writing every table. That makes schema changes dangerous, hides invariants, and would block the later service split of Notifications and Reconciliation.

## Options considered

### Option A - Shared tables, any module may read/write

- **Pros**: least code; joins are easy.
- **Cons**: no ownership; a change for one module breaks others; money invariants can be bypassed; impossible to split later without untangling queries.

### Option B - Separate database or schema per module now

- **Pros**: strongest boundary; each module can evolve independently.
- **Cons**: cross-module transactions (payment + hold + ledger) become distributed; more migration and connection configuration; disproportionate for the deadline and for a modular monolith.

### Option C - One schema, one owner per table, ports for access (chosen)

- **Pros**: keeps local transactions and simple operations; ownership is explicit and reviewable; modules can be extracted later by moving their tables.
- **Cons**: the database itself does not enforce module boundaries; discipline and review are required; cross-module foreign keys create coupling.

## Decision

1. **Every table has exactly one owning module.** Other modules may not write it, and may read it only through the owner's port/API.
2. **Cross-module references use immutable IDs**, not another module's JPA entity. A module's persistence layer maps only its own tables.
3. **Database foreign keys are allowed for referential integrity**, but they do not grant write access. No `ON DELETE CASCADE` across module-owned tables; deletion is a business action owned by the table owner.
4. **Flyway migrations are global and ordered**, but each migration names its owning module and only changes that module's tables. A migration touching another module's tables needs that owner's review.
5. **Balances are never stored as a mutable column.** Accounts derives available and held balances from append-only `ledger_entries`; the wallet row holds identity and status only.

### Ownership map

| Module | Owned tables | Notes |
|---|---|---|
| Accounts & Wallet | `customers`, `agents`, `wallets`, `holds`, `ledger_entries` | Source of truth for money; append-only ledger |
| Biller Catalog | `billers`, `services` | Biller/service metadata and limits |
| Payment Processing | `payments` | Payment lifecycle, idempotency key, retry state |
| Fraud Checks | `fraud_account_blocks` | Velocity blocks (FR-19) |
| Biller Integration | `biller_call_logs`, callback receipts | Added with the real adapters |
| Fees & Commissions | `fee_configs`, `promotions`, `commissions` | Added with the fees module |
| Notifications | `notification_messages`, `notification_attempts` | Added with the notifications module |
| Reconciliation | `settlement_files`, `reconciliation_reports`, `reconciliation_items` | Added with the reconciliation module |
| Shared platform | `audit_log` | Written through one audit port, read by support tooling |

### Current cross-module references

- `payments.customer_id` → `customers.id`, `payments.wallet_id` → `wallets.id` (Accounts owns both).
- `payments.biller_id` → `billers.id`, `payments.service_id` → `services.id` (Catalog owns both).
- `fraud_account_blocks.customer_id` → `customers.id`.
- `holds.wallet_id` → `wallets.id`; `ledger_entries.hold_id` → `holds.id`.

Known gap: the payment API currently accepts `billerId`/`serviceId` and relies on the database foreign key, because the Catalog module is not merged yet. When `BillerCatalogPort` lands, payment must validate an active biller/service and its amount range before saving the payment; the foreign key stays as a second line of defence.

## Consequences

- Positive: money invariants live in one module; schema changes have a clear reviewer; extracting Notifications or Reconciliation later means moving owned tables, not untangling shared writes.
- Negative: some reads need a port call instead of a join; cross-module FKs must be added in a defined order in migrations; the team must reject shortcuts such as a payment repository updating `wallets`.
- Enforcement: review checklist plus a future ArchUnit test for package dependencies. SQL grants per module are possible later but are not configured in Phase 2.

## Links

- `docs/design/plantuml/D3-er-diagram.puml`
- `src/main/resources/db/migration/`
- `docs/adr/ADR-001-architecture-style.md`
- `docs/adr/ADR-002-module-communication.md`
