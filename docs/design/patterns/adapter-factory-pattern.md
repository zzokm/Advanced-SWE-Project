# Adapter and Factory Patterns — Biller Integration

**Traceability:** FR-6, FR-7, FR-8, FR-9, FR-13–FR-15; hard cases #2, #3, #6 and #8; brief sections 2.2, 2.4, 2.7 and 3.
**Status:** ElectroCo, AquaCo and TopUpNet adapters, catalog bridge and settlement exports are on main through [PR #23](https://github.com/zzokm/Advanced-SWE-Project/pull/23) and [PR #27](https://github.com/zzokm/Advanced-SWE-Project/pull/27). Signed callback, state update and audit integration landed in [PR #41](https://github.com/zzokm/Advanced-SWE-Project/pull/41). Team ratification remains open under U-DEC-02 and v2 awaits U-DEC-01.

## The problem

Each biller has a different wire protocol, field vocabulary, error model and timing behavior. Payment processing should depend on one stable set of operations: inquire, pay and query status. A new provider should be selectable through catalog/configuration without changing payment orchestration (hard case #8).

## Before the patterns

Without a boundary, callers tend to branch on provider details:

```java
if (billerCode.equals("ELECTROCO")) {
    // JSON fields and ElectroCo-specific response mapping
} else if (billerCode.equals("AQUACO")) {
    // XML parsing, AquaCo error codes and different customer fields
}
```

This couples payment behavior to every biller's transport and makes timeout, status and failure handling inconsistent.

## Prompt and first answer

**Prompt used for the current design:** “Define a Java/Spring adapter boundary for biller inquiry, payment and payment-status lookup, plus a factory that selects an adapter by biller code. Keep payment orchestration independent from provider protocols, map provider results to common statuses, and cover an ElectroCo timeout.”

The initial design used a gateway interface and code-based factory, which fit the stated goal. Review found that merely defining the port did not route the payment module through it. The bridge now resolves payment UUIDs through active catalog services, validates configured fields and amount bounds before a hold, and carries the stored customer input through the payment-side port. The brief does not define ElectroCo v2 field names/signature, AquaCo XML schema, or TopUpNet callback payload/security, so none are claimed here.

## Final design in the repository

- `BillerGateway` is the provider-neutral adapter contract. It exposes `inquire(customerInput)`, `pay(paymentReference, amount, customerInput)` and `queryStatus(paymentReference)`, with common result/status types.
- `ElectroCoGateway` maps the current ElectroCo REST/JSON fields to that contract and converts transport timeouts to `BillerTimeoutException`.
- `BillerGatewayFactory` normalizes provider codes and resolves the registered adapter; unknown codes fail explicitly.
- `PaymentBillerAdapter` connects the UUID-based `BillerGatewayPort` and `BillInquiryPort` to the catalog and code-based factory. `TimedBillerGateway` applies the shared timeout to pay and status-query calls. In Docker Compose, `PAYLINK_BILLERS_INTEGRATION_ENABLED=true` selects this bridge; local tests keep the payment stubs unless the property is enabled.

## Critique and limits

The boundary reduces protocol coupling and gives each adapter focused tests. The TopUpNet receiver verifies HMAC signatures and guards duplicate state changes. Admin attribution remains a trusted-header boundary. The bridge maps stable failure codes and only returns a definite refusal as `REFUSED`; timeouts and unclassified errors remain indeterminate so `Unknown` keeps funds held. The retry worker queries status for `UNKNOWN` payments via PR #41.

## Pattern map

| Pattern | Code |
|---|---|
| Adapter | `src/main/java/com/paylink/biller/integration/BillerGateway.java`, `electroco/ElectroCoGateway.java` |
| Factory | `src/main/java/com/paylink/biller/integration/BillerGatewayFactory.java` |
| Payment bridge | `src/main/java/com/paylink/biller/integration/PaymentBillerAdapter.java` |
| Tests | `src/test/java/com/paylink/biller/integration/` |

## Follow-up verification

The AquaCo and TopUpNet adapters keep protocol mapping behind `BillerGateway`. PR #32 adds outage isolation and timeout TDD evidence. PR #41 adds the signed callback receiver and duplicate-safe application. PR #43 adds payment event/audit integration tests. ElectroCo v2 still requires U-DEC-01 approval and a changed-file report limited to integration/configuration.
