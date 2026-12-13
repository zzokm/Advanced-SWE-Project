# Biller Contract Proposals for Mock Integrations

**Status: proposed for team/instructor review; not a brief-specified or externally approved contract.**

The student brief defines protocol families and broad behavior, but it does not define all wire fields, callback authentication or duplicate identifiers. This document gives the team one concrete mock-to-adapter proposal to review. Until accepted, do not treat its field names or digest rules as externally mandated facts.

## AquaCo mock proposal

Brief constraints: SOAP-style XML over HTTP; responses take 2–4 seconds; field names and error codes differ from ElectroCo; payment above the bill amount is rejected.

Suggested mock endpoints:

- `POST /soap/inquiry` with XML `<InquiryRequest><AccountNo>…</AccountNo></InquiryRequest>`; response `<InquiryResponse><ResultCode>00</ResultCode><InvoiceRef>…</InvoiceRef><DueAmount>…</DueAmount></InquiryResponse>`.
- `POST /soap/payment` with XML `<PaymentRequest><InvoiceRef>…</InvoiceRef><PaidAmount>…</PaidAmount></PaymentRequest>`; response uses `ResultCode`, `TransactionNo` and `Message`. A non-success code maps to a known refusal; reject `PaidAmount` above the mock bill due amount.
- Both requests delay a configurable 2–4 seconds. Malformed XML and unknown accounts produce explicit error responses.

Names, envelope shape, result-code values and status-query behavior are proposal choices. Agree them before treating them as a shared API contract.

## TopUpNet callback proposal

Brief constraints: REST/JSON asynchronous behavior; payment first receives Accepted, then callback later reports success or failure; duplicate success callbacks are ignored and logged (FR-14, hard case #6).

Suggested mock:

- Payment response: `{ "status": "ACCEPTED", "providerReference": "…" }`.
- Callback: `{ "eventId": "UUID", "providerReference": "…", "status": "SUCCESS|FAILED", "reason": "…", "occurredAt": "ISO-8601" }`.
- Callback identifier: unique `eventId`; enforce idempotency on it, and additionally guard payment finalization by provider reference/payment state.
- Authentication: shared HMAC-SHA256 over the exact raw request body, sent in `X-TopUpNet-Signature`, with a configured secret; compare in constant time. Reject missing/invalid signatures. Keep secrets in environment/configuration, never in source control.
- A valid first event applies the Joy-owned payment-state update operation. Repeated event IDs are acknowledged without a second state transition or money movement and produce a duplicate audit/event record as agreed with Andrew.

All names and signing rules above are suggested defaults. Joy must expose a safe idempotent callback operation for payment state changes; Andrew must confirm the audit/event record contract. The team must approve the callback payload and authentication before this becomes a binding contract.

## ElectroCo v2 decision record needed

The brief says fields change, amounts convert from pounds to piasters, and each request is signed. It does not identify changed field names, signing algorithm, canonical bytes/string, key location, signature header, response signature expectations, or rounding behavior. This file intentionally does not invent those details. Once the team/instructor records them, implement v2 only in ElectroCo integration/configuration and list every changed file in the report.

## FR-27 refund policy decision needed

The brief says the customer may request a refund of a completed payment and support approves it. Section 2.5 makes `Completed` final. Proposed interpretation for review: preserve the completed payment as final, create a separate refund request with `PENDING/APPROVED/REJECTED` lifecycle, and on approval issue one idempotent ledger credit linked to the original payment. No automatic refund for `Unknown`; do not transition a completed payment to `Refunded` unless the team/instructor resolves the conflict with section 2.5. Owner and partial/full refund scope still need an explicit team decision.
