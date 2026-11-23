# C6 - User Stories: Fees, Fraud, and Configuration (FR-16 to FR-19, FR-24)

- **Deliverable:** Phase 1 Requirements Pack
- **Owner:** Member C (Yehia Elzokm - Quality & DevOps Lead)
- **Status:** Complete - ready for team review and integration into `requirements.md`
- **Traceability:** Student Brief Sections 2.6 (Business Rules), 2.7 (Hard Cases), and 3.2 (Functional Requirements)

---

## 1. Overview

This document specifies the functional requirements owned by **Member C** covering:
- Fee calculation logic, tiered rules, and promotional waivers (**FR-16**)
- Agent-assisted bill payments and commission distribution (**FR-17**)
- Single and daily payment limit enforcement (**FR-18**)
- Velocity rules for account abuse prevention (**FR-19**)
- Dynamic, runtime configuration management (**FR-24**)

All acceptance criteria are documented in standard **Given / When / Then** syntax with clear boundary conditions and traceability to the brief's business rules.

---

## 2. User Stories

### FR-16: Dynamic Fee Calculation & Promotions
- **Priority:** Must
- **Related Hard Case:** Hard Case #8 (configurability without modifying core code)
- **Module:** Fees & Commissions

**User Story:**
> **As a** Customer paying a utility bill,  
> **I want** the system to calculate the exact service fee according to the biller type, amount, and active promotions,  
> **So that** I am charged transparently and correctly before confirming the payment.

**Acceptance Criteria:**
1. **Scenario 1: Fixed fee for Electricity and Water**
   - **Given** an inquiry for an Electricity (ElectroCo) or Water (AquaCo) bill,
   - **When** the system calculates the service fee,
   - **Then** a fixed fee of **2.50 EGP** is applied regardless of bill amount.

2. **Scenario 2: Percentage fee for Mobile Top-Up**
   - **Given** an inquiry for a Mobile Top-Up (TopUpNet) of amount $A$,
   - **When** the system calculates the fee ($1.5\%$ of $A$),
   - **Then** the fee is $\max(1.00\text{ EGP}, A \times 0.015)$, rounded using exact Decimal arithmetic.

3. **Scenario 3: Tiered fee for Internet**
   - **Given** an inquiry for an Internet bill (NetCo),
   - **When** the bill amount is $\le 200.00\text{ EGP}$,
   - **Then** the service fee is **2.00 EGP**;
   - **When** the bill amount is $> 200.00\text{ EGP}$,
   - **Then** the service fee is **4.00 EGP**.

4. **Scenario 4: Promotional fee waiver**
   - **Given** an active promotion configured for a specific biller between dates $T_{\text{start}}$ and $T_{\text{end}}$,
   - **When** a payment is processed for that biller during the promotion window,
   - **Then** the service fee is overridden to **0.00 EGP**, and the promotion discount is logged.

---

### FR-17: Agent Assisted Payment & Commission Distribution
- **Priority:** Should
- **Related Hard Case:** N/A (Standard agent flow)
- **Module:** Accounts & Wallet / Fees & Commissions

**User Story:**
> **As an** Authorized PayLink Agent,  
> **I want** to pay utility bills on behalf of customers from my agent terminal,  
> **So that** walk-in cash customers can settle their bills and I earn a 40% commission on the service fee.

**Acceptance Criteria:**
1. **Scenario 1: Successful payment with commission credit**
   - **Given** an authenticated agent with sufficient funds in the agent terminal wallet,
   - **When** the agent submits a bill payment on behalf of a customer and the payment state transitions to `Completed`,
   - **Then** PayLink credits **40% of the collected service fee** to the agent's wallet as a `COMMISSION_CREDIT` ledger entry, and the remaining 60% is retained as PayLink fee income.

2. **Scenario 2: Failed payment does not credit commission**
   - **Given** an agent-initiated bill payment,
   - **When** the payment fails, times out to `Unknown`, or transitions to `Rejected`,
   - **Then** zero commission is credited to the agent, and any held agent balance is released without penalty.

3. **Scenario 3: Agent audit trail**
   - **Given** an agent completes a customer payment,
   - **When** ledger and transaction entries are created,
   - **Then** the record explicitly includes the `agent_id`, `terminal_id`, customer reference, fee collected, and commission paid.

---

### FR-18: Payment Limits & Threshold Rejections
- **Priority:** Must
- **Related Hard Case:** Hard Case #4 (concurrent / limit boundaries), Section 2.6 limits
- **Module:** Fraud Checks / Accounts & Wallet

**User Story:**
> **As the** PayLink Risk Engine,  
> **I want** to reject payment requests exceeding single-transaction or daily cumulative limits,  
> **So that** customers and the platform are protected from unauthorized transactions and regulatory non-compliance.

**Acceptance Criteria:**
1. **Scenario 1: Single payment boundary limits**
   - **Given** a payment initiation request,
   - **When** the total payment amount is $< 5.00\text{ EGP}$ or $> 10,000.00\text{ EGP}$,
   - **Then** the transaction is immediately `Rejected` with a clear message: `"Payment amount must be between 5.00 EGP and 10,000.00 EGP"`.

2. **Scenario 2: Daily cumulative limit for Basic account**
   - **Given** a customer with `BASIC` verification level whose cumulative payments today equal $4,800.00\text{ EGP}$,
   - **When** they attempt a payment of $300.00\text{ EGP}$ (totaling $5,100.00\text{ EGP}$),
   - **Then** the transaction is `Rejected` with reason: `"Daily limit of 5,000.00 EGP exceeded for Basic verification"`.

3. **Scenario 3: Daily cumulative limit for Verified account**
   - **Given** an upgraded customer with `VERIFIED` verification level whose cumulative payments today equal $28,000.00\text{ EGP}$,
   - **When** they attempt a payment of $1,500.00\text{ EGP}$ (totaling $29,500.00\text{ EGP} \le 30,000.00\text{ EGP}$),
   - **Then** the limit check passes and payment proceeds to `FundsHeld`.

4. **Scenario 4: Atomic limit calculation**
   - **Given** two concurrent payments arriving at the exact same moment from the same account that together exceed the daily limit,
   - **When** evaluated by the limit check rule,
   - **Then** only the first evaluated transaction succeeds; the second is rejected atomically.

---

### FR-19: Velocity Checks & Temporary Account Lockout
- **Priority:** Should
- **Related Hard Case:** Hard Case #4 (Rapid submission protection)
- **Module:** Fraud Checks

**User Story:**
> **As the** PayLink Security System,  
> **I want** to detect rapid repeated payment attempts and temporarily freeze the account,  
> **So that** automated brute-force attacks, scripting abuse, and accidental multi-clicks are mitigated.

**Acceptance Criteria:**
1. **Scenario 1: Velocity threshold exceeded**
   - **Given** an active customer account,
   - **When** more than 5 payment initiation requests are received from this account within a sliding window of 60 seconds,
   - **Then** the 6th request is rejected, the account is marked `is_blocked = true` with `blocked_until = now() + 10 minutes`, and an audit event is published.

2. **Scenario 2: Rejection during lockout period**
   - **Given** an account locked out due to velocity violation ($t < \text{blocked\_until}$),
   - **When** any new payment or top-up is attempted,
   - **Then** the request is rejected with HTTP 429 / Domain Error: `"Account temporarily blocked due to excessive activity. Try again in X minutes"`.

3. **Scenario 3: Automatic expiration of block**
   - **Given** a previously blocked account,
   - **When** the 10-minute cooldown period expires ($t \ge \text{blocked\_until}$),
   - **Then** subsequent valid payment attempts are processed normally without requiring manual customer support intervention.

---

### FR-24: Dynamic Configuration Management
- **Priority:** Should
- **Related Hard Case:** Hard Case #8 (Extensibility and configuration isolation)
- **Module:** Fees & Commissions / Fraud Checks

**User Story:**
> **As an** Administrator,  
> **I want** to modify fee parameters, payment limits, and promotional dates at runtime,  
> **So that** business policies can adapt immediately without restarting the application or redeploying containers.

**Acceptance Criteria:**
1. **Scenario 1: Update fee rules without redeployment**
   - **Given** an authenticated administrator with `ADMIN` role,
   - **When** the admin updates the electricity flat fee from 2.50 EGP to 3.00 EGP via the Admin API/UI,
   - **Then** the configuration change is persisted with an audit log record, and all subsequent fee calculations immediately use 3.00 EGP without application restart.

2. **Scenario 2: Schedule and activate promotion**
   - **Given** an admin creates a promotion for TopUpNet with `fee_override = 0.00` from `2026-12-01` to `2026-12-07`,
   - **When** the system clock reaches the start timestamp,
   - **Then** the promotion rule automatically becomes active for TopUpNet calculations.

3. **Scenario 3: Update daily and velocity thresholds**
   - **Given** risk management requests an increase in Basic account daily limit from 5,000 EGP to 7,500 EGP,
   - **When** the admin updates the limit configuration,
   - **Then** the fraud rule engine reloads the active threshold immediately, validated by subsequent transaction requests.

---

## 3. Traceability to Domain Design & Class Diagram (B1/B2)

| Requirement | Domain Entities / Ports Involved | Class Diagram Reference (B2) |
|---|---|---|
| **FR-16** | `FeeConfig`, `FeeStrategy`, `Promotion`, `FeeCalculationPort` | `Fees & Commissions` package |
| **FR-17** | `Agent`, `Commission`, `Wallet`, `LedgerEntry`, `FeeCalculationPort` | `Accounts & Wallet`, `Fees & Commissions` |
| **FR-18** | `Customer`, `VerificationLevel`, `FraudRulesEngine`, `FraudCheckPort` | `Accounts & Wallet`, `Fraud Checks` |
| **FR-19** | `Customer.isBlocked`, `Customer.blockedUntil`, `FraudRulesEngine` | `Accounts & Wallet`, `Fraud Checks` |
| **FR-24** | `FeeConfig`, `Promotion`, `AdminAuditPort` | `Fees & Commissions`, `Notifications / Audit` |
