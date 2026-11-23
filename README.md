# PayLink

A bill-payment and wallet backend, inspired by Fawry and Vodafone Cash. Customers pay utility bills (electricity, water, mobile, internet) from a digital wallet, and PayLink earns a service fee per payment.

The system must be correct with money (no double charges, no negative balances), easy to extend with new billers, and ready for peak load. It is built from requirements to a locally deployed CI/CD pipeline, using AI at every step.

**Main modules:** Accounts & Wallet, Biller Catalog, Payment Processing, Biller Integration, Fees & Commissions, Notifications, Fraud Checks, Reconciliation.

**Deadlines:** Phase 1 on Wed 25 Nov (30 pts), Phase 2 on Fri 18 Dec (60 pts), individual discussion from Sat 19 Dec (10 pts).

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
