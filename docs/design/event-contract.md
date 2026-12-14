# Event Contract

| Field | Value |
|---|---|
| Status | Proposed |
| Date | 2026-12-13 |
| Owner | Member D (Andrew), Notifications and Reconciliation |
| Publishers | Payment module (Member B) for `payment.*`; Reconciliation (Member D) for `settlement.received` |
| Related | ADR-002, ADR-004, FR-22, FR-23, FR-26, `D5-user-stories.md` |

## Purpose

This document fixes the names and contents of the domain events that travel through the broker (ADR-004). The publisher and the consumers build against it, so a renamed event or a missing field is a change to this document, not a surprise at runtime.

## Conventions

| Topic | Rule |
|---|---|
| Event names | Lowercase, dotted: `<subject>.<what happened>`. |
| Envelope | Every event has `eventId` (UUID), `eventName`, `eventVersion` (integer, starts at 1), `occurredAt` and `payload`. |
| Time | ISO-8601 with offset, for example `2026-12-12T14:03:11+02:00`. |
| Identifiers | UUIDs, as in the API conventions. |
| Money | Decimal strings with 2 places, for example `"352.50"`. Never floating point. |
| Delivery | At least once. A consumer can receive the same event twice. |
| Idempotency | Consumers record `eventId` and ignore a repeat. For notifications, the pair `paymentId` and `eventName` must also be unique, so a duplicate outcome produces one notification (FR-22, criterion 4). |
| Publishing rule | Publish only after the new state is stored (ADR-002). |
| Broker layout (suggested) | One topic exchange named `paylink.events`; the routing key is the event name. |

Envelope example:

```json
{
  "eventId": "7c1e0b52-4f5a-4c63-9d0e-2b7a1f3e8c91",
  "eventName": "payment.failed",
  "eventVersion": 1,
  "occurredAt": "2026-12-12T14:03:11+02:00",
  "payload": { }
}
```

## Events

### `payment.completed`

Published by the Payment module when a payment becomes `Completed`. This includes payments resolved later from `Unknown` (retry, callback or reconciliation).

| Field | Type | Notes |
|---|---|---|
| `paymentId` | UUID | |
| `paymentReference` | string | `payments.reference`, shown in the SMS (FR-22, criterion 1). |
| `customerId` | UUID | Who receives the notification. |
| `walletId` | UUID | |
| `agentId` | UUID or null | Present when an agent paid on behalf of the customer. |
| `billerId` | UUID | Notifications resolves the biller name for the message. |
| `serviceId` | UUID | |
| `billAmount` | money string | |
| `feeAmount` | money string | |
| `totalAmount` | money string | Total charged, shown in the SMS. |
| `billerReference` | string or null | The biller's own reference, if it gave one. |
| `resolvedBy` | `SYNC`, `RETRY`, `CALLBACK` or `RECONCILIATION` | How the final answer arrived. |
| `completedAt` | timestamp | |

Consumed by: Notifications (SMS and push receipt).

### `payment.failed`

Published by the Payment module when a payment becomes `Failed`. The hold is released and the payment moves to `Refunded` in the same use case, so the message tells the customer the amount is being returned (FR-22, criterion 2). A payment still in `Unknown` publishes nothing.

| Field | Type | Notes |
|---|---|---|
| `paymentId`, `paymentReference`, `customerId`, `walletId`, `agentId`, `billerId`, `serviceId` | as above | |
| `billAmount`, `feeAmount`, `totalAmount` | money string | `totalAmount` is the held amount being returned. |
| `failureCode` | string or null | One of the provider-neutral codes in `docs/design/biller-failure-codes.md`; null only when no code is available. |
| `failureReason` | string | A safe, stable reason. Notifications choose their customer text from the failure-code table; never show provider text. |
| `resolvedBy` | as above | |
| `failedAt` | timestamp | |

Consumed by: Notifications (SMS and push with a clear reason).

### `settlement.received`

Published by Reconciliation when a settlement file has been fetched or imported and stored. A Reconciliation worker consumes it, runs the comparison and stores the report. This lets Reconciliation run through the broker, as the brief requires, without changing how it reads payments (ADR-002: reconcile from the database).

| Field | Type | Notes |
|---|---|---|
| `settlementId` | UUID | The stored settlement file record. |
| `billerCode` | string | For example `ELECTROCO`. |
| `settlementDate` | date | `YYYY-MM-DD`, Africa/Cairo day. |
| `rowCount` | integer | |
| `source` | `PULL` or `MANUAL_IMPORT` | |
| `receivedAt` | timestamp | |

Consumed by: the Reconciliation worker. Processing the same `settlementId` twice gives the same report and changes no payment twice (FR-26, criterion 7).

## Who publishes and who consumes

| Event | Publisher | Consumer | Hard cases |
|---|---|---|---|
| `payment.completed` | Payment (Member B) | Notifications | #5, #6 |
| `payment.failed` | Payment (Member B) | Notifications | #3 |
| `settlement.received` | Reconciliation (Member D) | Reconciliation worker | #7 |

## Not defined on purpose

- **`payment.unknown`**: FR-22 asks for notifications on completion and failure only. The "being processed" answer in hard case #2 is the API response, not a notification.
- **`payment.refunded`**: the refund happens inside the same use case as `payment.failed`, and no consumer needs a separate event.
- **Account blocked or unblocked**: no user story asks for a notification.
- **`refund.approved` and `refund.rejected`**: only needed if FR-27 is built (the customer is notified on approval and rejection).

## Open points

- **Failure codes.** The provider-neutral list is recorded in `docs/design/biller-failure-codes.md`. The ElectroCo adapter maps a refusal to `BILLER_REFUSED`, and the payment bridge/persistence carries the code and safe reason through API results. Event publication and notification rendering remain follow-up work for the payment and notification owners.
- **Customer contact details.** `CustomerProfile` exposes only the verification level. Notifications needs the phone number and email, which the `customers` table holds. Needs a read method from the Accounts module (Member A).
- **Biller name.** `BillerCatalogService.findNameById(UUID)` provides a catalog read by ID, including inactive billers, for notifications resolving an event's `billerId`.
- **Push messages.** The schema has no push token, so push is a stub in the same way as the SMS provider.
