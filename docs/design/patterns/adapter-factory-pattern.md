# Adapter and Factory Patterns — Biller Integration

**Traceability:** FR-6, FR-7, FR-8, FR-9, FR-13–FR-15; hard cases #2, #3, #6 and #8; brief sections 2.2, 2.4, 2.7 and 3.
**Status:** documents the current ElectroCo v1 design. AquaCo, TopUpNet, callback processing and ElectroCo v2 are follow-up work; proposed protocols are not represented as approved external contracts.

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

The initial design used a gateway interface and code-based factory, which fit the stated goal. Review found that merely defining the port does not route the existing payment module through it; the payment module still has separate `BillerGatewayPort` and `BillInquiryPort` interfaces. A bridge and the required customer-input data are follow-up integration work. The brief does not define ElectroCo v2 field names/signature, AquaCo XML schema, or TopUpNet callback payload/security, so none are claimed here.

## Final design in the repository

- `BillerGateway` is the provider-neutral adapter contract. It exposes `inquire(customerInput)`, `pay(paymentReference, amount, customerInput)` and `queryStatus(paymentReference)`, with common result/status types.
- `ElectroCoGateway` maps the current ElectroCo REST/JSON fields to that contract and converts transport timeouts to `BillerTimeoutException`.
- `BillerGatewayFactory` normalizes provider codes and resolves the registered adapter; unknown codes fail explicitly.
- Payment currently uses its own payment-side ports and timeout wrapper. Connecting them to the factory is a separate change and remains necessary before the real adapter participates in the complete payment journey.

## Critique and limits

The boundary reduces protocol coupling and gives each adapter focused tests. It does not establish authentication, signature validation, callback replay protection, provider availability isolation, or actual payment routing by itself. The current factory is keyed by code, while payment persists a biller UUID; the integration bridge must resolve active catalog metadata and validate the biller/service relationship. Per-biller timeouts and error mapping must preserve the brief rule that `Unknown` keeps funds held until outcome is known.

## Pattern map

| Pattern | Code |
|---|---|
| Adapter | `src/main/java/com/paylink/biller/integration/BillerGateway.java`, `electroco/ElectroCoGateway.java` |
| Factory | `src/main/java/com/paylink/biller/integration/BillerGatewayFactory.java` |
| Tests | `src/test/java/com/paylink/biller/integration/` |

## Follow-up verification

When AquaCo and TopUpNet contracts are agreed, add protocol mapping and tests without changing payment orchestration. Verify hard cases #2, #3, #6 and #8 through application and database integration tests. For ElectroCo v2, report the exact changed file list and prove that only integration/configuration files changed, as required by section 3.
