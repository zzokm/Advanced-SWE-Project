# FR-27 refund of a completed payment: decision proposal (UJ-DEC-03)

Status: proposal for team approval. Nothing here is implemented. FR-27 is a "Could" requirement.

## What the brief says

- A customer can ask for a refund of a completed payment and support approves it (FR-27).
- Completed, Rejected and Refunded are final states (section 2.5). A payment may only move through
  the transitions in the table, and `Completed -> Refunded` is not one of them.

## Options

| Option | What it means | Trade-off |
|---|---|---|
| A. Do not build FR-27 | Record it as a "Could" that is left out, with the reason | No risk to the state machine and no new tests; the requirement is openly not delivered |
| B. Compensating refund | Keep the payment `Completed`. Support approval credits the wallet with a `REFUND` ledger line linked to the payment, and an audit entry records who and why. A new `refund_requests` table tracks requested, approved and rejected | Keeps section 2.5 intact and the ledger append-only; needs a table, two endpoints and tests |
| C. New payment state | Add `Completed -> Refunded` | Breaks the section 2.5 rule that Completed is final; rejected |

## Proposal

Choose **A** for this delivery and write it in the report as a deliberate decision, unless the team
has time left after the Must items. If the team prefers to build it, use **B**:

- Wallet side (Roaa): `WalletOperations` credits the customer with an `EntryType.REFUND` line using
  the payment id as the reference, so repeating the call credits once.
- Payment side (Joy): the payment stays `COMPLETED`; a refund request records the approval.
- Both sides write an audit entry with the support employee, time and reason (FR-25).

An agent commission that was paid on the original payment would need a decision too (reverse it or
keep it); the proposal is to leave it unchanged and say so.

## Needs

Team or instructor approval, as the task register requires.
