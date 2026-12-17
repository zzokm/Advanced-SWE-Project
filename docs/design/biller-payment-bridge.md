# Payment and Biller Bridge

**Traceability:** FR-6–FR-9, FR-13–FR-15, FR-22; hard cases #2, #3, #6 and #8.
**Status:** ElectroCo catalog/payment bridge merged in PR #23 at main `1c91e64`. AquaCo and TopUpNet adapter/mock additions are in a follow-up branch and are not yet merged.

## Request routing

`PaymentBillerAdapter` implements the payment module's `BillerGatewayPort` and `BillInquiryPort`. It resolves `(billerId, serviceId)` against an active biller and service in the catalog, then looks up the protocol-specific `BillerGateway` by the catalog biller code through `BillerGatewayFactory`.

Inquiry accepts either the existing `customerReference` field or a `customerInput` object. The legacy reference is mapped only when the service has exactly one configured field. Payment accepts named values in `customerInput`. The bridge rejects inactive or mismatched catalog IDs, unknown fields, missing required values, values that fail a configured pattern, and amounts outside the service range before creating a payment or placing a wallet hold. Error text identifies the field but never repeats a submitted value.

Docker Compose enables the adapter with `PAYLINK_BILLERS_INTEGRATION_ENABLED=true`. The default application profile keeps the payment placeholders for isolated tests. Migrations seed ElectroCo, AquaCo and TopUpNet services for the Docker demo. AquaCo requires `accountNo`; TopUpNet requires `mobileNumber` and takes a decimal-string `amount` during inquiry.

## Payment and status results

| Biller outcome | Payment port result | Payment behavior |
|---|---|---|
| `COMPLETED` | `CONFIRMED` with external reference | Capture the hold and complete once. |
| `FAILED` / `REJECTED` | `REFUSED` with a stable failure code and safe reason | Mark failed, release the hold, retain failure code/reason for the response and audit/event consumers. |
| `ACCEPTED`, `UNKNOWN`, timeout, malformed response or unclassified adapter error | `TIMEOUT` / indeterminate | Leave payment `UNKNOWN` and funds held; never refund automatically. |

Stable failure codes and customer-safe messages are in [`biller-failure-codes.md`](biller-failure-codes.md). `PaymentBillerAdapter.queryStatus` maps a status lookup without re-submitting the payment. The retry worker still calls the submit operation for an `UNKNOWN` payment; Joy's J-PAY-02 change must switch it to the query operation before this is considered complete.

## Data storage

Validated customer input is stored as JSON text on the payment so an idempotent replay and retry can refer to the same service fields. It is not included in the payment response or application logs. V300 adds `customer_input`; V301 adds `failure_code`; V310 seeds the local ElectroCo service. Database retention and encryption-at-rest are deployment concerns and remain outside this mock integration change.

## Remaining integration work

- The payment retry caller must query status instead of resubmitting an indeterminate payment (J-PAY-02, Joy).
- The payment failure event must carry `failureCode`, and the notification owner must select customer text from the stable code list (Andrew/Joy event work).
- AquaCo and TopUpNet mock protocols are documented in [`../biller-contract-proposals.md`](../biller-contract-proposals.md). Yehia adopted those mock defaults for implementation; team/instructor ratification remains open.
- AquaCo has no status-query operation in the adopted proposal; unresolved results remain `UNKNOWN`. TopUpNet delivers final status by signed callback, but callback application remains blocked on Joy's idempotent payment-state operation and Andrew's audit/event convention.
- `ElectroCoJourneyIntegrationTest` covers register, wallet top-up, inquiry, and payment with a database and a local ElectroCo HTTP server. It is an in-process integration test; Docker Compose acceptance still needs a Docker-capable run.
