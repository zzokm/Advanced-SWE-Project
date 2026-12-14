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
The Compose stack starts the ElectroCo, AquaCo and TopUpNet mock billers with the application, PostgreSQL and RabbitMQ. The current branch includes the AquaCo/TopUpNet mock work; that branch is still pending review and merge.

| URL | Purpose |
|---|---|
| `http://localhost:8080/actuator/health` | Health check (application and database) |
| `http://localhost:8080/v3/api-docs` | OpenAPI 3 document |
| `http://localhost:8080/swagger-ui.html` | Swagger UI |

Stop the stack with `docker compose down`; add `-v` to also delete the database volume.

After the stack is healthy, run the API/database journey against the seeded ElectroCo mock with Python 3:

```bash
python scripts/compose_journey.py
```

The script registers a customer, tops up the wallet, inquires on an electricity bill, pays it through ElectroCo, and checks that the hold is cleared and the balance reflects the charge. CI runs this same journey after Compose health passes.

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

`POST /api/v1/payments` returns the original result when the same idempotency key and payload are sent again, and `409` when the key is reused with a different payload. Pass biller-specific values in `customerInput`, for example `{"meterNumber":"123456"}`. Active catalog fields are validated before a payment is stored or money is held. The same values are retained with the payment for retries and are not returned in payment API responses or logged. Money is held before the biller is called; a biller that does not answer within 10 seconds (`paylink.payment.biller-timeout-ms`) makes the payment `UNKNOWN` with the money still held. The biller bridge exposes a status query; the scheduled retry caller still needs to use it instead of resubmitting an `UNKNOWN` payment.

`POST /api/v1/payments/inquiry` creates no payment and moves no money. Send either `customerInput` or the legacy `customerReference` field; the latter maps to the only configured service input field. It answers `422` when the bill is outside the configured service range or the total would break the customer's daily limit, and `502` when the biller cannot answer. All limits are configuration values under `paylink.limits`.

Example:

```bash
curl -X POST http://localhost:8080/api/v1/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-key-1" \
  -d '{"customerId":"...","walletId":"...","billerId":"...","serviceId":"...","billAmount":100.00,"customerInput":{"meterNumber":"123456"}}'
```

## Integration mode

Outside Docker Compose, the payment application uses `com.paylink.payment.stub.PlaceholderPortConfiguration` unless `paylink.billers.integration.enabled=true`; the placeholder biller confirms immediately and the placeholder inquiry returns 350.00 EGP. Docker Compose enables the catalog bridge and seeds ElectroCo, AquaCo and TopUpNet services. ElectroCo's payment path is merged to main; the AquaCo and TopUpNet adapter/mock additions are in a follow-up branch pending review.

For the Compose demo, read biller/service UUIDs from `GET /api/v1/billers`, then call inquiry and payment with `customerInput`. ElectroCo requires `meterNumber`; AquaCo requires `accountNo` and rejects payment above the due amount; TopUpNet requires `mobileNumber` and uses the requested decimal-string amount for inquiry. An inactive/mismatched service, unknown input field, missing required input, invalid pattern, or out-of-range amount is rejected before a wallet hold. `UNKNOWN` retains funds; do not treat a timeout as a failed payment.

The mock contracts and settlement CSV are documented in [`docs/biller-contract-proposals.md`](docs/biller-contract-proposals.md) and [`docs/design/settlement-file-contract.md`](docs/design/settlement-file-contract.md). TopUpNet's mock can send an HMAC-signed callback, but PayLink's callback receiver/state update is not complete until Joy's idempotent payment operation and Andrew's audit/event convention are integrated. Its accepted payments therefore remain pending in PayLink until that work lands.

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
