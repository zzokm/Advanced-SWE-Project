# B4 - User Stories: Payment and Integration (FR-9 to FR-15)

**Owner**: Member B (Joy)  
**Status**: Draft - for team review  
**Source**: PayLink Phase 1 Task Distribution (B4), Project Brief sections 2.2, 2.5, 2.6, 2.7, 3.2

## Scope

Write 7 stories: pay, idempotency, life cycle, holds, timeout to Unknown, TopUpNet callbacks, 3+ billers. Each story links to relevant hard case(s) from section 2.7.

---

## FR-9 - Pay a bill from wallet

- **Priority**: Must
- **Related hard case(s)**: #4 (concurrent payments, balance covers only one), #1 (duplicate request safety is reinforced by FR-10)
- **User story**: As a **Customer**, I want to **pay a utility bill from my wallet** so that **I can settle my bill without visiting the biller office**.

**Acceptance criteria (Given/When/Then)**

1. **Given** an authenticated customer with sufficient available wallet balance and a valid bill inquiry result,  
   **When** the customer confirms payment for a supported biller service,  
   **Then** the system creates a payment, calculates fee and total, executes the payment flow, and returns the payment reference and current state.

2. **Given** a customer with insufficient available balance for the total amount (bill + fee),  
   **When** they attempt to pay,  
   **Then** the system rejects the payment with a clear reason and does not create a money charge.

3. **Given** two payments from the same wallet arrive at the same moment and the balance covers only one,  
   **When** both are processed,  
   **Then** one succeeds and the other is rejected; the wallet balance never goes negative.

---

## FR-10 - Idempotent payment requests

- **Priority**: Must
- **Related hard case(s)**: #1 (same payment sent twice due to slow network)
- **User story**: As a **Customer**, I want **repeated payment requests with the same idempotency key to return the original result** so that **network retries do not charge me twice**.

**Acceptance criteria (Given/When/Then)**

1. **Given** a payment request with an idempotency key that has already been successfully processed,  
   **When** the same request is sent again with the same idempotency key,  
   **Then** the system returns the original payment result and does not create a second payment or second charge.

2. **Given** a payment request with the same idempotency key but different payload (amount, biller, customer, or service),  
   **When** the request is received,  
   **Then** the system rejects it as an idempotency conflict with a clear error (no duplicate charge).

3. **Given** duplicate requests arrive concurrently,  
   **When** processing occurs,  
   **Then** only one payment execution path commits; all duplicates receive the same final/original outcome.

---

## FR-11 - Payment life cycle enforcement

- **Priority**: Must
- **Related hard case(s)**: #2 (timeout to Unknown), #3 (biller refusal to Failed), #6 (duplicate callback should not create invalid transition)
- **User story**: As the **Payment Processing system**, I want **every payment to follow only the allowed life-cycle transitions in section 2.5** so that **money and payment states remain correct and auditable**.

**Acceptance criteria (Given/When/Then)**

1. **Given** a newly created payment,  
   **When** fraud checks pass and wallet funds are sufficient,  
   **Then** the payment transitions `Initiated -> FundsHeld`; otherwise it transitions `Initiated -> Rejected`.

2. **Given** a payment in `FundsHeld`,  
   **When** the biller request is sent,  
   **Then** it transitions to `SentToBiller`; it cannot skip directly to `Completed`, `Failed`, or `Refunded`.

3. **Given** a payment in `SentToBiller`,  
   **When** the biller confirms, refuses, or times out,  
   **Then** it transitions only to `Completed`, `Failed`, or `Unknown` respectively.

4. **Given** a payment in `Unknown`,  
   **When** the biller later confirms or later refuses/reconciliation finds no payment,  
   **Then** it transitions only to `Completed` or `Failed`; it must never transition directly to `Refunded`.

5. **Given** a payment in `Failed`,  
   **When** the hold is released to the wallet,  
   **Then** it transitions to `Refunded`; `Completed`, `Rejected`, and `Refunded` are final states.

---

## FR-12 - Hold funds before biller call and release on failure

- **Priority**: Must
- **Related hard case(s)**: #3 (AquaCo refuses with error code), #2 (timeout keeps money held until resolved)
- **User story**: As a **Customer**, I want **PayLink to hold my funds before calling the biller and release them if payment fails** so that **I am not charged for an unconfirmed or refused payment**.

**Acceptance criteria (Given/When/Then)**

1. **Given** a valid payment request that passes fraud checks,  
   **When** payment processing begins,  
   **Then** the system moves total amount (bill + fee) from available balance to held balance and creates hold/ledger records before sending the request to the biller.

2. **Given** a payment whose biller call fails or is refused,  
   **When** the payment becomes `Failed`,  
   **Then** the hold is released, ledger entries record the release, and the customer can see the reason.

3. **Given** a payment in `Unknown` due to timeout,  
   **When** the biller has not been confirmed as unpaid,  
   **Then** funds remain held; they are released only after transition to `Failed` and then `Refunded`.

---

## FR-13 - Timeout to Unknown with retry rules

- **Priority**: Must
- **Related hard case(s)**: #2 (ElectroCo takes 12 seconds to answer)
- **User story**: As a **Customer**, I want **timed-out payments to be marked as being processed and safely re-queried** so that **temporary biller delays do not cause double charges or premature refunds**.

**Acceptance criteria (Given/When/Then)**

1. **Given** a live biller payment request has been sent,  
   **When** no answer is received within 10 seconds,  
   **Then** the payment transitions to `Unknown`, the customer is told it is being processed, and money stays held.

2. **Given** a payment is in `Unknown`,  
   **When** retry schedule runs,  
   **Then** the system re-queries biller status up to 3 times (after 1, 5, and 15 minutes) before waiting for reconciliation.

3. **Given** a retry or later status query confirms the biller received payment,  
   **When** confirmation is processed,  
   **Then** the payment becomes `Completed` once and no duplicate charge is applied.

4. **Given** a retry/reconciliation determines the biller did not receive payment,  
   **When** the result is processed,  
   **Then** the payment becomes `Failed`, hold is released, and refund flow can proceed.

---

## FR-14 - Asynchronous TopUpNet callbacks with duplicate ignoring

- **Priority**: Must
- **Related hard case(s)**: #6 (TopUpNet calls callback twice with "success")
- **User story**: As the **Payment Processing system**, I want **to accept asynchronous TopUpNet callbacks and ignore duplicates** so that **async biller confirmations complete payments exactly once**.

**Acceptance criteria (Given/When/Then)**

1. **Given** a TopUpNet payment was accepted asynchronously,  
   **When** TopUpNet calls the callback URL with `success` or `failed`,  
   **Then** the system validates the callback, matches it to the payment, and applies the allowed state transition.

2. **Given** TopUpNet sends the same `success` callback more than once,  
   **When** duplicate callbacks are received,  
   **Then** the payment completes once; subsequent duplicates are ignored/idempotently acknowledged and logged.

3. **Given** a callback arrives for an already final incompatible state,  
   **When** processing occurs,  
   **Then** the system does not apply an invalid transition; it records the event for audit/support investigation.

---

## FR-15 - Support at least 3 billers with different formats

- **Priority**: Must
- **Related hard case(s)**: #8 (adding a new biller touches only integration/config), #3/#6 (format/protocol differences handled by adapters)
- **User story**: As a **Customer/Admin**, I want **PayLink to support at least three billers with different protocols/formats** so that **payments can be processed consistently across heterogeneous biller systems**.

**Acceptance criteria (Given/When/Then)**

1. **Given** ElectroCo (REST JSON, fast, immediate confirmation), AquaCo (SOAP-style XML over HTTP, slower, rejects above bill amount), and TopUpNet (REST JSON async callback) are configured,  
   **When** a customer performs inquiry/payment flows for each,  
   **Then** PayLink processes them through biller-specific adapters behind a common integration contract.

2. **Given** each biller has different input fields and error formats,  
   **When** inquiry or payment responses are received,  
   **Then** the system normalizes results into PayLink domain outcomes/states without exposing biller-specific protocol details to core payment logic.

3. **Given** AquaCo rejects a payment above the bill amount,  
   **When** the adapter receives the error,  
   **Then** the payment becomes `Failed` with a clear mapped reason and the hold is released.

4. **Given** a new biller needs to be added later,  
   **When** the team implements it,  
   **Then** only a new integration adapter and configuration are added; existing core modules remain unchanged (design target).

## Traceability Notes

- **Section 2.5**: FR-11 and related stories must enforce the exact state table.
- **Section 2.6**: Timeout 10s for live billers; Unknown retries at 1/5/15 minutes, max 3 retries.
- **Section 2.7**: Hard-case links are explicit per story for Phase 2 test planning.
- **B1/B2/B3 consistency**: Stories use same terms: hold, ledger, idempotency key, Unknown, callback, adapter/port.
