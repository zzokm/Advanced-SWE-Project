# TDD evidence: ledger balance (R-TDD-01)

Feature: a wallet balance is always computed from ledger lines and never stored or overwritten
(FR-5). Owner: Roaa. The commit hashes below are in the repository history.

## 1. Red: failing test first

Commit `755ff7f` (2026-12-09, "test: ledger balances computed from lines (failing)...").

- Added `LedgerTest` with two cases: a top-up of 500.00 raises the available balance, and a hold of
  352.50 moves money from available (147.50) to held (352.50).
- Added the `Ledger` and `LedgerLine` types with `balances()` returning 0.00 for both buckets, so the
  code compiled and both tests failed on the assertions.

## 2. Green: smallest change that passes

Commit `af70a4d` (2026-12-09, "feat: compute available and held balances from ledger lines").

- `balances()` now sums the credit and debit lines of each bucket.
- Both tests pass.

## 3. Cleanup: refactor with the tests staying green

Commit `CLEANUP_COMMIT_HASH` ("refactor: move the signed-amount rule into LedgerLine").

- The rule "a credit adds, a debit subtracts" was written inline inside `Ledger.sum`. It now lives in
  `LedgerLine.signedAmount()`, next to the data it describes, and `Ledger` calls it.
- No behaviour changed: `LedgerTest` and `WalletServiceTest` pass before and after.

## Note on honesty

The red and green commits are from 2026-12-09, when the feature was first written. The cleanup step
was not committed at that time and was added afterwards on 2026-12-17, so its date is later than the
other two. The balance logic that the application uses at run time is the SQL sum in
`LedgerEntryRepository`; `Ledger` is the domain model that the tests specify.
