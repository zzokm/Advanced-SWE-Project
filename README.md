# PayLink

A bill-payment and wallet backend, inspired by Fawry and Vodafone Cash. Customers pay utility bills (electricity, water, mobile, internet) from a digital wallet, and PayLink earns a service fee per payment.

The system must be correct with money (no double charges, no negative balances), easy to extend with new billers, and ready for peak load. It is built from requirements to a locally deployed CI/CD pipeline, using AI at every step.

**Main modules:** Accounts & Wallet, Biller Catalog, Payment Processing, Biller Integration, Fees & Commissions, Notifications, Fraud Checks, Reconciliation.

**Deadlines:** Phase 1 on Wed 25 Nov (30 pts), Phase 2 on Fri 18 Dec (60 pts), individual discussion from Sat 19 Dec (10 pts).

## Run Locally

Requirements: Docker Desktop (with Compose). Nothing else needs to be installed.

```bash
docker compose up -d --build
```

The application waits for PostgreSQL, applies Flyway migrations and starts on port `8080`.

| URL | Purpose |
|---|---|
| `http://localhost:8080/actuator/health` | Health check (application and database) |
| `http://localhost:8080/v3/api-docs` | OpenAPI 3 document |
| `http://localhost:8080/swagger-ui.html` | Swagger UI |

Stop the stack with `docker compose down`; add `-v` to also delete the database volume.

For local development without Docker, use JDK 21 and a running PostgreSQL, then:

```bash
./mvnw spotless:check
./mvnw test
./mvnw spring-boot:run
```

The Docker image, CI pipeline and the rest of the team use Java 21, so Java 21 is the supported version.

## API

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/v1/customers` | Register a customer and create their wallet |
| `GET` | `/api/v1/wallets/{walletId}/balance` | Available and held balance |
| `GET` | `/api/v1/wallets/{walletId}/transactions` | Wallet ledger history |
| `POST` | `/api/v1/wallets/{walletId}/top-ups` | Top up a wallet |
| `POST` | `/api/v1/payments` | Pay a bill; requires the `Idempotency-Key` header |
| `POST` | `/api/v1/payments/inquiry` | Bill inquiry: bill, fee, total and remaining daily limit |
| `GET` | `/api/v1/payments/{paymentId}` | Payment status |

`POST /api/v1/payments` returns the original result when the same idempotency key and payload are sent again, and `409` when the key is reused with a different payload. Money is held before the biller is called; a biller that does not answer within 10 seconds (`paylink.payment.biller-timeout-ms`) makes the payment `UNKNOWN` with the money still held, and it is retried after 1, 5 and 15 minutes before waiting for reconciliation.

`POST /api/v1/payments/inquiry` creates no payment and moves no money. It answers `422` when the bill is outside 5.00-10,000.00 EGP or the total would break the customer's daily limit (5,000.00 EGP basic, 30,000.00 EGP verified), and `502` when the biller cannot answer. All limits are configuration values under `paylink.limits`.

Example:

```bash
curl -X POST http://localhost:8080/api/v1/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-key-1" \
  -d '{"customerId":"...","walletId":"...","billerId":"...","serviceId":"...","billAmount":100.00}'
```

## Temporary Integration Stubs

The Fees and Biller Integration modules are still owned by other team members. Until their adapters are merged, `com.paylink.payment.stub.PlaceholderPortConfiguration` supplies a `0.00` fee, a biller that confirms immediately, and an inquiry that returns `paylink.ports.stub-bill-amount` (350.00 EGP). It is enabled by `paylink.ports.stubs-enabled` and must be removed or disabled for the final integration; it is not production behaviour.

Because the Biller Catalog API is not merged yet, paying a bill against PostgreSQL also requires `billers` and `services` rows. The H2 tests do not enforce these foreign keys.

## Design and Requirements

| Document | Location |
|---|---|
| Requirements pack | `docs/requirements/` |
| Architecture (B1) | `docs/design/architecture/B1-architecture.md` |
| Diagrams (PlantUML sources) | `docs/design/plantuml/` |
| Prompt log | `docs/prompt-log.md` |
| Phase 2 report draft | `docs/report/phase-2-report.md` |
| Project brief and task distribution | `Project Context/` |

## Tech Stack

| Area | Choice |
|---|---|
| Language / Framework | Java, Spring Boot |
| Database | Relational DB with schema migrations |
| API docs | OpenAPI |
| Diagrams | PlantUML or Mermaid |
| Containers | Docker, Docker Compose |
| CI/CD | GitHub Actions |

## Team Roles

| Member | Name | ID | Role |
|---|---|---|---|
| A | Roaa Abdelfatah | 20240203 | Requirements & Product Lead |
| B | Joy Magdy | 20240149 | Architecture Lead |
| C | Yehia Elzokm | 20242447 | Quality & DevOps Lead |
| D | Andrew Remon | 20240094 | Documentation & Integration Lead |

## Prompt Logging

Every AI prompt that influences our work is logged in `/docs/prompt-log.md`, one table row per prompt.

**Table format:**

| Date | Author | Stage | Tool and model | Prompt | Summary of answer | Verdict |
|---|---|---|---|---|---|---|
| YYYY-MM-DD | Member name | Requirements / Design / Code / Tests / CI / ADR | e.g. ChatGPT GPT-5 | Full prompt text | 2 lines max | Accepted / Fixed / Rejected, and why |

**Rules:**
- Write structured prompts: role, context, constraints, output format, and an example when useful.
- Log the verdict honestly. Rejected or fixed answers earn marks when the reason is explained.
- Phase 1 needs at least 5 entries, including 2 where the first answer was wrong and the prompt was improved.
- Name the AI tool in the commit message when AI wrote more than half of a change.
- Never paste passwords, real personal data, or other teams' code into an AI tool.
- Each member logs their own prompts. Member D reviews the log for completeness.
