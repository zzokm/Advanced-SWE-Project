# Settlement File Contract

| Field | Value |
|---|---|
| Date | 2026-12-13 |
| Owner | Member D (Andrew), Reconciliation |
| Implemented by | Biller mocks (Member C, Yehia); Reconciliation reader (Member D) |
| Related | FR-26, hard case #7, `docs/requirements/D5-user-stories.md`, `docs/design/architecture/B1-architecture.md`, ADR-002, ADR-003 |

## Purpose

The brief says each biller sends a nightly settlement file listing every payment it received, and that PayLink compares it with its own records (brief sections 2.2 and 2.3). It does not define the file layout. This document is the single contract between the biller mocks, which produce the file, and the Reconciliation module, which reads it.

All biller mocks produce this one canonical format, so Reconciliation needs one parser. If a real biller later uses a different layout, only a reader behind `SettlementFilePort` changes.

## File format

One CSV file per biller per day. UTF-8, comma-separated, with a header row.

**File name:** `settlement_<BILLER_CODE>_<YYYY-MM-DD>.csv`, for example `settlement_ELECTROCO_2026-12-12.csv`.

```
payment_reference,biller_reference,amount,paid_at
PAY-3f2c9a1e-7b44-4d0e-9a53-1c2f8e6d5b10,ELEC-PAY-PAY-3f2c9a1e-7b44-4d0e-9a53-1c2f8e6d5b10,350.00,2026-12-12T14:03:11+02:00
```

| Column | Type | Meaning |
|---|---|---|
| `payment_reference` | text | The `paymentReference` PayLink sends to the biller. Matches `payments.reference` (format `PAY-<uuid>`, unique). |
| `biller_reference` | text | The biller's own identifier for the payment (the mock's `externalReference`). Shown in the report only; not used for matching. |
| `amount` | decimal string, 2 places | Amount received by the biller, in EGP. This is the **bill amount without PayLink's service fee**. Compared with `payments.bill_amount`, never with `total_amount`. |
| `paid_at` | ISO-8601 timestamp with offset | When the biller accepted the payment. |

## Rules

- A row means the biller received and accepted that payment. There is no status column. Payments the biller did not receive, or refused, are not listed.
- The file's day is the Africa/Cairo calendar day.
- Money uses exact decimals. No floating point, no thousands separators, `.` as the decimal separator.
- A file is **malformed** if any row has a missing column, an amount that is not a 2-place decimal, or an unparseable `paid_at`. The whole file is then rejected, the error is reported, and no payment is changed (FR-26, criterion 6).
- A header-only file counts as **empty** and is rejected the same way (FR-26, criterion 6).
- A biller and day pair is unique. Processing the same file again produces the same report and changes no payment twice (FR-26, criterion 7).
- A payment listed twice makes the file malformed.


## Delivery

Each biller mock exposes:

```
GET /api/settlements/<YYYY-MM-DD>
```

Response: `200` with `Content-Type: text/csv` and the file body described above. The nightly reconciliation job calls this endpoint for each active biller.

PayLink also needs a support endpoint to import a file manually, for tests and demos. Its path is not fixed by this contract and will be defined in the OpenAPI document under the `/api/v1` base path.

Returns 202 with the settlement id, and the report id once the file has been compared

## How Reconciliation uses the file

For each biller and day, rows are matched to PayLink payments by `payment_reference`. The outcomes below come from FR-26 in `D5-user-stories.md`.

| Situation | Result |
|---|---|
| Listed, and PayLink has it as `Completed` with the same bill amount | Matched |
| Listed, and PayLink has it as `Failed` | Flagged for support review. State is not changed automatically (hard case #7). |
| PayLink has it as `Completed` but it is not listed | Flagged for support review |
| Listed with a different amount | Flagged, report shows both amounts |
| Listed but unknown to PayLink | Flagged |
| PayLink has it as `Unknown` and it is listed | Becomes `Completed` |
| PayLink has it as `Unknown` and it is not listed | Becomes `Failed` |

## Requirements on the biller mocks

- Build the file from the payments the mock accepted that day. The mock keeps the amount and the acceptance time of each accepted payment.
- Provide a configuration switch to add or drop a row, so a discrepancy can be demonstrated.
- AquaCo and TopUpNet produce this same CSV.

ElectroCo implements `GET /api/settlements/<YYYY-MM-DD>` in `mocks/electroco/server.py`. Its `BILLER_SETTLEMENT_DISCREPANCY` setting accepts `none` (default), `add` (one synthetic unknown payment row), or `drop` (omit the latest accepted row for the requested day). The endpoint includes only payments whose mock outcome is `PAID`; refusals are excluded. The date filter uses `Africa/Cairo` even if a stored timestamp has another offset. AquaCo and TopUpNet mocks implement the same endpoint and discrepancy setting in the follow-up branch.

## Dependencies and open points

- **Bill amount sent to the biller.** Resolved by Member B (Joy) on 2026-12-13: `PaymentService` now sends `billAmount` in `initiate` and `payment.getBillAmount()` when retrying an `Unknown` payment. The wallet hold, limits and fraud checks still use the total (bill plus fee), because the customer pays both. Regression tests `PaymentServiceTest.initiatePaymentConfirmed_holdsThenCharges` and `retryingAnUnknownPaymentSendsTheBillAmountNotTheTotalToTheBiller` assert the biller receives `350.00` while the customer is charged `352.50`. Member C keeps the biller mocks reading this `amount` column as the bill amount, never the total.
- **Header-only file.** FR-26 criterion 6 says an empty file is rejected. A day with no payments would therefore be rejected. The team has not decided whether that case needs separate handling.
- **Hard case #7 tests** use fixture CSV files and do not depend on the mocks. The mock endpoint is needed for the end-to-end Docker demo.
- **Implementation status.** ElectroCo mock conforms to the file contract on main. AquaCo and TopUpNet CSV generation and tests are in the follow-up branch, pending review and merge. TopUpNet exports successful asynchronous outcomes only. Its callback still cannot update PayLink payment state until Joy's callback operation and Andrew's audit/event convention are available.
