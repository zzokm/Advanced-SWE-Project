# PayLink Phase 1: Task Assignment

- **Deadline:** Wednesday 25 November (30 points)
- **Target Finish:** Tuesday night
- **Tech Stack:** Decided by the whole team before implementation starts (not owned by any single member)

---

## Team Roster & Roles

| Member | Name | ID | Role | Responsibilities Summary |
|---|---|---|---|---|
| **Member A** | **Roaa Abdelfatah** | 20240203 | Requirements & Product Lead | Problem summary, stakeholders, user stories (FR-1 to FR-8), ambiguity & decision log, use-case diagram, requirements PDF |
| **Member B** | **Joy Magdy** | 20240149 | Architecture Lead | Modular monolith design, domain class diagram, payment state diagram, user stories (FR-9 to FR-15) |
| **Member C** | **Yehia Elzokm (Me)** | 20242447 | Quality & DevOps Lead | Repo setup, skeleton app & DB, Docker & Compose, GitHub Actions CI, non-functional requirements, user stories (FR-16 to FR-19, FR-24), submission checklist |
| **Member D** | **Andrew Remon** | 20240094 | Documentation & Integration Lead | Sequence diagrams (pay & refund), ER diagram, prompt log owner, user stories (FR-20 to FR-23, FR-25 to FR-28), diagram consistency review |

---

## Member A: Requirements & Product Lead (Roaa Abdelfatah)

### A1: Problem Summary and Stakeholders
- **Description:** Write the PayLink problem in our own words (not copied from the brief). List stakeholders: customers, agents, billers, admins, support, management, regulators.
- **Notes:** Sets the structure of `requirements.md` for everyone else.

### A2: User Stories: Accounts, Wallet, Catalog (FR-1 to FR-8)
- **Description:** Write 8 stories with given/when/then criteria and MoSCoW priority. Cover registration, verification upgrade, balance/history, top-up, ledger, admin billers, biller list.
- **Notes:** FR-5 (ledger) is critical. Balances are computed, never overwritten.

### A3: Ambiguity and Decision Log
- **Description:** List the questions the AI asked and the ambiguities we found, with a decision for each.
- **Notes:** Collect inputs from all members. Examples: is NetCo in scope, what happens to a payment stuck in Unknown, can a refund go partial.

### A4: Use-Case Diagram
- **Description:** Actors: Customer, Agent, Admin, Support, Billers, SMS provider. Generate with AI, then correct.
- **Notes:** Must match the actor and role names in the user stories.

### A5: Requirements PDF
- **Description:** Compile the final PDF from `requirements.md`, including the other members' sections.
- **Notes:** Final assembly happens Tuesday.

---

## Member B: Architecture Lead (Joy Magdy)

### B1: Architecture Design
- **Description:** Design a layered or hexagonal modular monolith with 6 modules (Accounts/Wallet, Catalog, Payment, Biller Integration, Fees, Notifications) plus Fraud and Reconciliation. Define package layout and each module's public interface.
- **Notes:** Needed for the report and as the basis for Phase 2.

### B2: Domain Class Diagram
- **Description:** Cover Customer, Agent, Wallet (available + held balance), LedgerEntry, Payment, Biller, Fee strategy, and the other core classes.
- **Notes:** AI commonly misses the held balance and the ledger. Log it as a "wrong first answer" (see D4).

### B3: Payment State Diagram
- **Description:** Model section 2.5 exactly: `Initiated`, `FundsHeld`, `SentToBiller`, `Completed`, `Failed`, `Unknown`, `Rejected`, `Refunded`. Allow only the listed transitions.
- **Notes:** `Unknown` must never go to `Refunded` directly (it goes via `Failed`). Check the AI output against the table.

### B4: User Stories: Payment and Integration (FR-9 to FR-15)
- **Description:** Write 7 stories: pay, idempotency, life cycle, holds, timeout to Unknown, TopUpNet callbacks, 3+ billers.
- **Notes:** Link each story to its hard case from section 2.7.

---

## Member C: Quality & DevOps Lead (Yehia Elzokm - Me)

### C1: Repository Setup
- **Description:** Private GitHub repo, add instructor and TAs, protect `main`, require PRs with 1 reviewer, issue/PR templates.
- **Notes:** Do this first (Sunday). Everyone needs the repo to commit.

### C2: Skeleton App and DB
- **Description:** Empty app (health endpoint) plus relational DB, migrations folder, one smoke test.
- **Notes:** Stack to be agreed by the whole team before starting.

### C3: Docker and Compose
- **Description:** Dockerfile for the app and one `docker-compose.yml` with app + DB. Verify `docker compose up` from a clean clone.
- **Notes:** Test on a machine that has never run the project.

### C4: GitHub Actions CI
- **Description:** Workflow on every push: build, lint, run at least 1 test.
- **Notes:** Must be green on the `phase-1` tag. Coverage reporting is Phase 2, but leave room for it.

### C5: Non-Functional Requirements (at least 6, measurable)
- **Description:** Define them with numbers from the brief: zero double charges, 100 payments/s for 1 min, 70% coverage, 100% audit records, biller outage isolation, adding a biller touches only the integration module.
- **Notes:** Each needs a measurement method, not just a target.

### C6: User Stories: Fees, Fraud, Config (FR-16 to FR-19, FR-24)
- **Description:** Write 5 stories: fee rules including promotion, rejection reasons, velocity rule, editable config.
- **Notes:** Business-rule numbers go in config, not code.

### C7: Tagging and Submission Checklist
- **Description:** Verify everything is merged, tag `phase-1`, confirm the pipeline is green on the tag, then check the clean-clone test.
- **Notes:** Last gate before submit.

---

## Member D: Documentation & Integration Lead (Andrew Remon)

### D1: Sequence Diagram: "Pay a Bill"
- **Description:** Cover all 9 steps of section 2.2: limits, inquiry, fee, fraud chain, hold, biller call, confirm, notify. Include a failure path.
- **Notes:** Must match B2 class names and B3 states.

### D2: Sequence Diagram: "Refund a Failed Payment"
- **Description:** Failed, hold released, Refunded, ledger entries, notification.
- **Notes:** Cross-check with the state diagram.

### D3: ER Diagram
- **Description:** At least 10 tables: `customers`, `wallets`, `ledger_entries`, `holds`, `payments`, `billers`, `services`, `fees_config`, `audit_log`, `notifications`, etc.
- **Notes:** Must be consistent with the class diagram. Money columns use exact decimals.

### D4: Prompt Log Owner
- **Description:** Maintain `/docs/prompt-log.md`. Each member adds their own entries as they work. Make sure at least 5 entries exist, including 2 wrong-first-answer cases.
- **Notes:** The brief rewards honest rejections.

### D5: User Stories: Support, Notifications, Audit, Reconciliation, Admin (FR-20 to FR-23, FR-25 to FR-28)
- **Description:** Write 8 stories.
- **Notes:** Total with the other members is 28 stories, above the minimum of 25.

### D6: Diagram Consistency Review and AI-Error Documentation
- **Description:** Cross-check all diagrams against each other and document each AI error we found and fixed (worth half of the 10 diagram points).
- **Notes:** Run on Tuesday after the diagrams are merged.
