# Biller Failure Codes

| Field | Value |
|---|---|
| Status | Provider-neutral code set/payment propagation merged in PRs #16 and #23; AquaCo/TopUpNet mappings merged in PR #27; main CI #49661789493 passed. Payment lifecycle event publication remains tracked by A-EVT-01. |
| Related | FR-22, hard cases #2 and #3, A-EVT-01, `docs/design/event-contract.md` |

Adapters must translate provider-specific failure values into this stable, provider-neutral set. Customer-facing messages use the text below and must never expose a biller's raw code or response body.

| Code | Meaning | Customer-safe message |
|---|---|---|
| `BILLER_REFUSED` | The biller explicitly refused or rejected the payment. | The biller declined this payment. |
| `BILLER_ERROR` | The biller returned an error or could not be reached, without definitive evidence of refusal. | The biller returned an error; your payment is being checked. |
| `BILLER_TIMEOUT` | The biller did not respond within the configured timeout. | The biller did not respond; your payment is being checked. |
| `INVALID_BILLER_RESPONSE` | The response was malformed or did not contain a recognized outcome. | The biller response could not be confirmed; your payment is being checked. |

`BILLER_TIMEOUT` and `INVALID_BILLER_RESPONSE` are indeterminate outcomes: keep funds held and do not send a failure/refund notification until the payment is resolved. `BILLER_REFUSED` is a definite failure and can be passed to the payment module for failure handling. `BILLER_ERROR` must be treated as indeterminate unless the adapter has definitive evidence that the biller did not accept the payment.

The ElectroCo adapter exposes `BillerFailureCode` with these values and maps a provider refusal to `BILLER_REFUSED`. Its integration API errors use `code` and `reason` fields. `PaymentBillerAdapter` passes codes to the payment port, and the payment aggregate/API persist and return the stable code with its safe reason. The payment failure event still needs to carry the code when the event publisher is implemented; notification text is selected from this table.
