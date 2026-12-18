# Wallet side of FR-27 refunds (R-REF-01)

Decision UJ-DEC-03 (approved): full refunds only, requested by the customer and approved by support.
The original payment stays `COMPLETED`; a separate refund record is linked to it (Joy); the wallet is
credited exactly once (Roaa); support approval calls the wallet credit (Yehia).

## How to call it

```java
RefundResult result = refundOperations.refundCompletedPayment(paymentId, refundId);
```

`RefundOperations` is implemented by `WalletService`. `refundId` is the id of the refund request and
is the idempotency key.

| Situation | Result |
|---|---|
| Payment was charged and not refunded yet | Full charged amount (bill plus fee) is credited; returns `REFUNDED` |
| Same `refundId` again | Nothing changes; returns `ALREADY_REFUNDED` |
| Another `refundId` for a payment that is already refunded | `IllegalStateException` ("already been refunded") |
| Hold is not charged (still held, or released after a failure) | `IllegalStateException` |
| No hold for the payment | `IllegalArgumentException` |
| `refundId` missing | `IllegalArgumentException` |

## What it writes

- One `REFUND` ledger line (direction `CREDIT`, bucket `AVAILABLE`) linked to the payment and the hold,
  with the `refundId` as its correlation id. A database index on wallet, correlation id and entry
  type also prevents a duplicate.
- One `WALLET_REFUND_CREDITED` audit entry with the payment, refund id and amount.
- The balance is read from the ledger as before, so it rises by the charged amount.

The wallet takes the amount from the charged hold, so a caller cannot refund more or less than was
charged. The agent commission paid on the original payment is not reversed.

## Tests

`WalletRefundTest`: full amount credited, one ledger line linked to the payment, same refund twice
credits once, a second refund id is refused, uncharged payments are refused, unknown payment and
missing refund id.
