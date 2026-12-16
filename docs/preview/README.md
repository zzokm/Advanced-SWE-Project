# PayLink Persistent Preview Wallet

This document describes the isolated, persistent, and reseedable **Preview Wallet** architecture used by PayLink in Phase 2.

## 1. Purpose & Isolation Guarantees

- **Real & Persistent:** Unlike static frontend-only mocks, Preview Mode operates against a real customer and wallet persisted in PostgreSQL (`customers`, `wallets`, `ledger_entries`, `holds`, `payments`, `verification_requests`, and `audit_log`).
- **Separate from Main Wallet:** Preview Mode uses a dedicated deterministic customer/wallet pair (`00000000-0000-4000-8000-000000000101` / `00000000-0000-4000-8000-000000000201`). Entering or exiting Preview Mode never modifies or overwrites the live wallet stored in `sessionStorage("paylink-wallet")`, and uses separate `paylink-preview-*` session recovery keys.
- **Reseeds on Redeployment:** `PreviewSeedService` listens for Spring Boot's `ApplicationReadyEvent` (controlled by `paylink.preview.seed-on-startup`, enabled by default in production/Docker and disabled in unit tests) and atomically wipes and reseeds all preview records on every application startup/redeployment.

## 2. Deterministic & Traceable Identifiers

| Entity | Deterministic UUID / Key | Notes |
|---|---|---|
| Preview Customer | `00000000-0000-4000-8000-000000000101` | `Nadia El-Masry (Preview)`, `+201099990001`, `VERIFIED` tier |
| Preview Wallet | `00000000-0000-4000-8000-000000000201` | Currency: `EGP`, Status: `ACTIVE` |
| Actor ID | `preview-seeder` | Recorded on all seeded `ledger_entries` and `audit_log` rows |
| Top-Ups | `PRV-TOPUP-202612-001` .. `004` | 4 card top-ups totaling `42,000.00 EGP` |
| Completed Payments | `PRV-PAY-{BILLER}-001..003` | 8 settled payments across ElectroCo, AquaCo, TopUpNet |
| Failed/Released Payment | `PRV-PAY-AQUACO-FAIL` | `622.50 EGP` held and released back to `AVAILABLE` |
| Pending (`UNKNOWN`) Holds | `PRV-PAY-AQUACO-UNK`, `PRV-PAY-TOPUPNET-UNK` | 2 active holds totaling `1,713.75 EGP` |

## 3. Exact Ledger Math & Baseline Balances

All preview balances are derived strictly from append-only `ledger_entries` (never stored or overwritten as scalar columns):

| Movement Category | Count | Amount (EGP) | Bucket Effect |
|---|---:|---:|---|
| Card Top-Ups (`TOP_UP`) | 4 | `+42,000.00` | Credits `AVAILABLE` |
| Completed Bill Payments (`HOLD_CREATED` + `HOLD_CAPTURED`) | 8 | `-14,492.50` | Debits `AVAILABLE` -> `HELD` -> Captured |
| Failed Payment (`HOLD_CREATED` + `HOLD_RELEASED`) | 1 | `0.00` net (`622.50` cycled) | Debits `AVAILABLE` -> `HELD` -> Released back to `AVAILABLE` |
| Pending `UNKNOWN` Payments (`HOLD_CREATED`, `ACTIVE` hold) | 2 | `-1,713.75` available / `+1,713.75` held | Held in `HELD` pending biller confirmation |
| **Resulting Available Balance** | — | **`25,793.75 EGP`** | `42,000.00 - 14,492.50 - 1,713.75` |
| **Resulting Held Balance** | — | **`1,713.75 EGP`** | `952.50 + 761.25` |

## 4. API & Proxy Endpoints

- `GET /api/v1/preview/account` — Returns the isolated preview customer & wallet metadata (lazily seeding if absent).
- `POST /api/v1/preview/reset` — Explicitly resets and reseeds the preview wallet back to the baseline dataset.
- Both routes are allowlisted in [routes.ts](../../frontend/lib/routes.ts) and handled by [PreviewController.java](../../src/main/java/com/paylink/preview/PreviewController.java) and [PreviewSeedService.java](../../src/main/java/com/paylink/preview/PreviewSeedService.java).
