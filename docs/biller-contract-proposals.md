# Biller Contract Proposals for Mock Integrations

**Status: adopted for implementation by Yehia on 2026-12-14; mock contract only. Team/instructor ratification remains open.**

The student brief defines protocol families and broad behavior, but it does not define all wire fields, callback authentication or duplicate identifiers. This document gives the team one concrete mock-to-adapter proposal to review. Until accepted, do not treat its field names or digest rules as externally mandated facts.

## AquaCo mock proposal

Brief constraints: SOAP-style XML over HTTP; responses take 2–4 seconds; field names and error codes differ from ElectroCo; payment above the bill amount is rejected.

Suggested mock endpoints:

- `POST /soap/inquiry` with XML `<InquiryRequest><AccountNo>…</AccountNo></InquiryRequest>`; response `<InquiryResponse><ResultCode>00</ResultCode><InvoiceRef>…</InvoiceRef><DueAmount>…</DueAmount></InquiryResponse>`.
- `POST /soap/payment` with XML `<PaymentRequest><InvoiceRef>…</InvoiceRef><PaidAmount>…</PaidAmount></PaymentRequest>`; response uses `ResultCode`, `TransactionNo` and `Message`. A non-success code maps to a known refusal; reject `PaidAmount` above the mock bill due amount.
- Both requests delay a configurable 2–4 seconds. Malformed XML and unknown accounts produce explicit error responses.

The payment request also carries `<PaymentReference>PAY-<uuid></PaymentReference>` so the mock can emit the exact PayLink reference in the shared settlement CSV. `InvoiceRef` is the account number returned by the inquiry, and `PaidAmount` is the bill amount only. Result code `00` accepts; `10` means unknown account/invoice; `12` means refused because payment exceeds the due amount; other codes are provider errors. The mock delays requests by 3 seconds by default and permits a configured delay from 2 to 4 seconds. An unknown inquiry account returns code `10`.

Names, envelope shape, result-code values and status-query behavior are mock protocol choices. The current proposal has no status-query operation; the adapter therefore preserves unresolved outcomes as `UNKNOWN` rather than guessing a query contract. Add such an operation only after a team decision if an AquaCo timeout must be resolved by polling.

## TopUpNet callback proposal

Brief constraints: REST/JSON asynchronous behavior; payment first receives Accepted, then callback later reports success or failure; duplicate success callbacks are ignored and logged (FR-14, hard case #6).

Suggested mock:

- Inquiry amount is customer supplied for a mobile top-up and is quoted using exact decimal arithmetic; no provider invoice lookup is made.
- Initial request: `POST /api/payments` with `{ "paymentReference": "PAY-<uuid>", "mobileNumber": "…", "amount": "50.00" }`.
- Payment response: HTTP 202 with `{ "status": "ACCEPTED", "providerReference": "…" }`.
- Callback: `{ "eventId": "UUID", "providerReference": "…", "status": "SUCCESS|FAILED", "reason": "…", "occurredAt": "ISO-8601" }`.
- Callback identifier: unique `eventId`; enforce idempotency on it, and additionally guard payment finalization by provider reference/payment state.
- Authentication: shared HMAC-SHA256 over the exact raw request body, sent in `X-TopUpNet-Signature`, with a configured secret; compare in constant time. Reject missing/invalid signatures. Keep secrets in environment/configuration, never in source control.
- A valid first event applies the Joy-owned payment-state update operation. Repeated event IDs are acknowledged without a second state transition or money movement and produce a duplicate audit/event record as agreed with Andrew.

The mock waits 60 seconds by default before finalizing and attempting callback delivery. `TOPUPNET_CALLBACK_URL` and `TOPUPNET_CALLBACK_SECRET` enable delivery; `TOPUPNET_FINAL_STATUS` selects `SUCCESS` or `FAILED`; `TOPUPNET_DUPLICATE_CALLBACK=true` sends the same successful event twice for hard case #6. Its settlement endpoint lists only successful callbacks. The PayLink receiver, transactional state update and duplicate audit/event handling are on main via PR #41.

The exact callback proposal is adopted for mock implementation by Yehia on 2026-12-14. It remains a mock contract, not a claim about an external provider. PR #41 integrates the state update and audit/event handling. The team should record ratification of the callback and header-auth conventions under U-DEC-02.

## ElectroCo v2 mock contract

The user approved this PayLink mock contract on 2026-12-17 for implementation. This records project approval for the mock; external ElectroCo specifications and instructor ratification have not been verified.

- Inquiry sends `meterId` and signs its UTF-8 value.
- Payment sends `paymentReference`, `meterId` and integer `amountPiasters`. Convert EGP by multiplying by 100 using exact decimal arithmetic and reject fractional piasters.
- Sign the UTF-8 string `paymentReference + "\n" + meterId + "\n" + amountPiasters` without a trailing newline using HMAC-SHA256. Send lowercase hexadecimal in `X-ElectroCo-Signature`.
- The status query signs the payment reference. Responses retain the existing mock response shape.
- Set `ELECTROCO_VERSION=v2` and supply `ELECTROCO_V2_SIGNING_KEY` to both application and mock. The default remains v1. Keep keys outside source control. Response signatures and key rotation are outside this mock contract and remain unverified.

### Changed files for the v2 implementation

- `src/main/java/com/paylink/biller/integration/electroco/ElectroCoGateway.java`
- `src/main/java/com/paylink/biller/integration/electroco/ElectroCoProperties.java`
- `src/main/resources/application.yml` and `src/main/resources/application-docker.yml`
- `mocks/electroco/server.py` and `docker-compose.yml`
- `src/test/java/com/paylink/biller/integration/electroco/ElectroCoGatewayTest.java`

The implementation merged in PR #46 and signed CI journeys were added in PR #50. Contract tests cover canonical signatures, integer conversion, missing keys and fractional piasters.

## FR-27 approved refund policy

The brief says the customer may request a refund of a completed payment and support approves it. Section 2.5 makes `Completed` final. The approved project policy is to preserve the completed payment as final, create a separate refund request with `PENDING/APPROVED/REJECTED` lifecycle, and on approval issue one idempotent ledger credit linked to the original payment. No automatic refund for `Unknown`; do not transition a completed payment to `Refunded` because completed payments remain final. The user approved full refunds only. Joy owns refund records, Roaa owns ledger credit, and Yehia owns support review endpoints.
