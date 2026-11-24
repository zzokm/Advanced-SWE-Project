# D5 - User stories: Support, Notifications, Audit, Reconciliation, Admin (FR-20 to FR-23, FR-25 to FR-28)

## FR-20 - A support employee can search a payment by reference and see its full history

- **Priority:** Must
- **Related hard case(s):** #2 (biller answers after 12 s, so the payment is Unknown), #3 (AquaCo refuses, so the payment is Failed), #7 (settlement file disagrees with PayLink's record)
- **User story:** As a **Support employee**, I want to **search for a payment by its reference and see its full history**, so that **I can explain to a customer what happened to their money and decide whether a payment needs follow-up**.

**Acceptance criteria (Given/When/Then)**

1.  **Given** a payment exists with reference `PL-20261124-000123`
    **When** the Support employee searches for that reference
    **Then** the system returns that payment with its reference, customer, biller and service, amount, fee, total, current state and creation time.

2.  **Given** a payment has moved through several states (for example Initiated → FundsHeld → SentToBiller → Unknown → Failed → Refunded)
    **When** the Support employee opens the payment
    **Then** the system lists every state transition in order, each with its timestamp and the event that caused it.

3.  **Given** a payment has ledger entries, a hold, biller requests and responses, retry attempts and notifications
    **When** the Support employee views its history
    **Then** the system shows each related ledger entry (amount and type), the hold and its release or conversion, each biller call with its outcome, each retry with its time, and the delivery status of each notification.

4.  **Given** a payment is in Unknown, or in Failed with a biller error code
    **When** the Support employee views the payment
    **Then** the system shows that the payment is awaiting biller confirmation, or shows the biller's refusal code and message, along with the retry attempts made so far.

5.  **Given** reconciliation has flagged a difference for a payment (for example the settlement file lists it but PayLink has it as Failed)
    **When** the Support employee views the payment
    **Then** the system displays the flagged difference alongside the payment history.

6.  **Given** no payment exists with the reference entered
    **When** the Support employee searches for it
    **Then** the system returns a clear "payment not found" result and does not return any other customer's payment.

7.  **Given** a user who does not have the Support or Admin role (for example a Customer or an Agent)
    **When** they try to search payments by reference
    **Then** the system denies the request.

8.  **Given** the Support employee is viewing a payment's history
    **When** they use the search and detail view
    **Then** no payment state, ledger entry or balance can be changed from that view.

---

## FR-21 - A support employee can block and unblock an account

- **Priority:** Should
- **Related hard case(s):** None directly. A blocked account feeds the "blocked-account" fraud check of section 2.2 step 4, which sends a new payment to Rejected.
- **User story:** As a **Support employee**, I want to **block and unblock a customer account**, so that **I can stop suspicious activity quickly and restore access once the concern is resolved**.

**Acceptance criteria (Given/When/Then)**

1.  **Given** a customer account is active
    **When** the Support employee blocks it and enters a reason
    **Then** the account status becomes Blocked, and the system records who blocked it, when, and the reason.

2.  **Given** a customer account is Blocked
    **When** the customer submits a new payment
    **Then** the payment moves from Initiated to Rejected with the reason "account blocked", and no funds are held.

3.  **Given** a payment of the account is already in FundsHeld or SentToBiller when the account is blocked
    **When** the biller responds
    **Then** the payment continues through its normal life cycle (Completed, Failed or Unknown).

4.  **Given** a customer account is Blocked
    **When** the Support employee unblocks it
    **Then** the account status becomes Active, the action is recorded with who and when, and the customer can create new payments again.

5.  **Given** the Support employee is blocking an account
    **When** they submit the request without a reason
    **Then** the system rejects the request and the account status does not change.

6.  **Given** an account is already Blocked (or already Active)
    **When** the Support employee blocks (or unblocks) it again
    **Then** the system reports that the account is already in that status and creates no duplicate change record.

7.  **Given** a user who does not have the Support or Admin role
    **When** they try to block or unblock an account
    **Then** the system denies the request.

8.  **Given** an account is blocked or unblocked
    **When** the action completes
    **Then** an audit log entry is written with the actor, time, target account and reason (see FR-25).

---

## FR-22 - A customer receives an SMS and a push message on completion and on failure

- **Priority:** Must
- **Related hard case(s):** #3 (AquaCo refusal, so the customer gets an SMS with a clear reason), #5 (SMS provider is down when a payment completes)
- **User story:** As a **Customer**, I want to **receive an SMS and a push message when my payment completes or fails**, so that **I know the result of my payment and, if it failed, why and what happens to my money**.

**Acceptance criteria (Given/When/Then)**

1.  **Given** a payment moves to Completed
    **When** the Notifications module handles the event
    **Then** the customer receives one SMS and one push message containing the payment reference, biller, amount and total charged.

2.  **Given** a payment moves to Failed because the biller refused it (for example an AquaCo error code)
    **When** the Notifications module handles the event
    **Then** the customer receives one SMS and one push message that state a clear, customer-readable reason (not the raw biller code) and that the held amount is being returned.

3.  **Given** a notification is created for a payment event
    **When** the message text is produced
    **Then** it is generated from a message template for that event type and channel, filled with the payment data.

4.  **Given** a payment has already produced its completion notification
    **When** the same outcome is received again (for example a duplicate TopUpNet callback)
    **Then** no second notification is sent.

5.  **Given** the SMS provider is down when a payment completes
    **When** the SMS cannot be sent
    **Then** the payment stays Completed, the push message is still sent, and the SMS is handed to the retry rules of FR-23.

6.  **Given** a notification has been sent or attempted
    **When** support or the system reads the notification history
    **Then** each notification shows its channel, payment reference, status and time.

---

## FR-23 - Failed notifications are retried 3 times then marked undelivered

- **Priority:** Should
- **Related hard case(s):** #5 (SMS provider is down when a payment completes; the SMS is retried and finally marked undelivered)
- **User story:** As a **Customer**, I want **a failed SMS or email to be retried automatically and its final outcome recorded**, so that **I still get my receipt when the provider recovers, and support can see which messages never arrived**.

**Acceptance criteria (Given/When/Then)**

1.  **Given** an SMS or email send attempt fails
    **When** the notification retry runs
    **Then** the system sends it again, up to 3 retries.

2.  **Given** a notification failed on its first attempt
    **When** a retry succeeds
    **Then** its status becomes Delivered and no further retries are made.

3.  **Given** a notification has failed its first attempt and all 3 retries
    **When** the third retry fails
    **Then** its status becomes Undelivered and no further attempts are made.

4.  **Given** a notification ends as Undelivered
    **When** the payment is read
    **Then** the payment state and the customer's wallet balance are unchanged.

5.  **Given** a notification has been retried
    **When** support views the notification record
    **Then** the record shows each attempt with its time and result, and the final status.

6.  **Given** the retry count is defined in configuration (value 3)
    **When** the configured value is changed
    **Then** the system uses the new value without a code change.

---

## FR-25 - Every money movement and admin action is written to an audit log

- **Priority:** Must
- **Related hard case(s):** #1 (duplicate payment request, so no second charge or second audit record), #6 (duplicate TopUpNet callback, so no second money movement or audit record)
- **User story:** As an **Admin**, I want **every money movement and every admin action recorded in an audit log with who, when and why**, so that **we can prove what happened to any amount of money and meet auditability and regulator expectations**.

**Acceptance criteria (Given/When/Then)**

1.  **Given** any ledger entry is created (top-up, hold, release, final charge, fee income, commission, refund)
    **When** the movement is saved
    **Then** an audit record exists with who triggered it, when, why (the reason or event), the amount and the related payment or wallet.

2.  **Given** an Admin adds, edits or disables a biller or service, or changes a fee or limit value
    **When** the action is saved
    **Then** an audit record exists with the actor, time, the affected item and the old and new values.

3.  **Given** a Support employee blocks or unblocks an account, or approves or rejects a refund
    **When** the action is saved
    **Then** an audit record exists with the actor, time, target and reason.

4.  **Given** a money movement is being saved
    **When** the audit record cannot be written
    **Then** the money movement is not saved, so no movement exists without an audit record.

5.  **Given** a repeated request with the same idempotency key, or a duplicate biller callback, is received
    **When** the system returns the original result or ignores the duplicate
    **Then** no new ledger entry and no new money-movement audit record is created.

6.  **Given** an audit record exists
    **When** any user or process tries to edit or delete it
    **Then** the system does not allow it.

7.  **Given** audit records exist
    **When** an Admin searches by payment reference, account, actor or date range
    **Then** the matching records are returned in time order.

---

## FR-26 - The system produces a daily reconciliation report from a settlement file

- **Priority:** Should
- **Related hard case(s):** #7 (the nightly settlement file lists a payment PayLink has as Failed; the difference is flagged for support to review)
- **User story:** As a **Support employee**, I want **a daily reconciliation report that compares PayLink's payments with each biller's settlement file**, so that **I can review every difference and resolve payments that are still uncertain**.

**Acceptance criteria (Given/When/Then)**

1.  **Given** a biller's settlement file for a given day is available
    **When** the reconciliation runs
    **Then** the system produces a report for that biller and day showing the number of matched payments and the list of differences.

2.  **Given** the settlement file lists a payment that PayLink has as Failed
    **When** the reconciliation runs
    **Then** the payment is flagged in the report as a difference for support review, and its state is not changed automatically.

3.  **Given** PayLink has a payment as Completed that the settlement file does not list
    **When** the reconciliation runs
    **Then** the payment is flagged in the report for support review.

4.  **Given** a payment appears in both PayLink and the file with a different amount
    **When** the reconciliation runs
    **Then** the report shows both amounts and flags the difference. A reference in the file that PayLink does not have is also flagged.

5.  **Given** a payment is in Unknown
    **When** the settlement file lists it, or does not list it
    **Then** the payment becomes Completed if it is listed, and Failed if reconciliation finds no payment, following the transitions of section 2.5.

6.  **Given** a settlement file is malformed or empty
    **When** the reconciliation runs
    **Then** the system rejects the file, reports the error, and changes no payment.

7.  **Given** a settlement file has already been reconciled
    **When** the same file is processed again
    **Then** the report is the same and no payment is changed twice.

8.  **Given** a report has been produced
    **When** a Support employee opens it
    **Then** they can view it by biller and date, and each flagged line links to the payment history (FR-20).

---

## FR-27 - A customer can request a refund of a completed payment; support approves it

- **Priority:** Could
- **Related hard case(s):** None directly. It relies on the Completed-payment and ledger rules of FR-5 and FR-11.
- **User story:** As a **Customer**, I want to **request a refund of a completed payment that I should not have made**, so that **a Support employee can review my case and return my money when it is justified**.

**Acceptance criteria (Given/When/Then)**

1.  **Given** a customer owns a payment in Completed
    **When** the customer requests a refund and gives a reason
    **Then** a refund request is created with status Pending, linked to the payment, and the customer sees that it is awaiting review.

2.  **Given** a payment is in any state other than Completed (for example Unknown, Failed or Refunded)
    **When** the customer requests a refund for it
    **Then** the system rejects the request with a clear reason.

3.  **Given** a payment belongs to another customer
    **When** a customer requests a refund for it
    **Then** the system denies the request.

4.  **Given** a payment already has a Pending or Approved refund request
    **When** the customer submits another request for it
    **Then** the system rejects it and shows the existing request.

5.  **Given** a refund request is Pending
    **When** a Support employee approves it
    **Then** the amount is returned to the customer's wallet through new ledger entries, the request status becomes Approved, and the customer is notified.

6.  **Given** a refund request is Pending
    **When** a Support employee rejects it and enters a reason
    **Then** the request status becomes Rejected, no money moves, and the customer is notified with the reason.

7.  **Given** a refund request is already Approved
    **When** the Support employee approves it again, or the request is received twice
    **Then** the wallet is credited only once.

8.  **Given** a refund request is approved or rejected
    **When** the decision is saved
    **Then** an audit record is written with the actor, time and reason (see FR-25).

---

## FR-28 - An admin can view daily totals: payments, fees earned, commissions paid, failures per biller

- **Priority:** Could
- **Related hard case(s):** #3 (a biller refusal produces a Failed payment that is counted in failures per biller)
- **User story:** As an **Admin**, I want to **view daily totals of payments, fees earned, commissions paid and failures per biller**, so that **I can monitor the business and spot a biller that is having problems**.

**Acceptance criteria (Given/When/Then)**

1.  **Given** payments exist on a given day
    **When** the Admin selects that date
    **Then** the system shows the number and total amount of completed payments, the total fees earned, and the total commissions paid for that day.

2.  **Given** some payments on a given day ended in Failed
    **When** the Admin views the totals for that day
    **Then** the system shows the number of failed payments for each biller.

3.  **Given** no payments were made on a selected day
    **When** the Admin views that day
    **Then** the system shows zero for every total and does not return an error.

4.  **Given** the totals are displayed
    **When** they are compared with the ledger entries of the same day
    **Then** fees earned and commissions paid match the sum of the corresponding ledger entries.

5.  **Given** the totals contain money amounts
    **When** they are calculated and displayed
    **Then** they use exact decimal values in EGP with two decimal places, not floating-point values.

6.  **Given** a user who does not have the Admin role
    **When** they try to view the daily totals
    **Then** the system denies the request.

---

## Open points for the ambiguity and decision log (A3)

| # | FR | Question | Proposed decision |
|---|---|---|---|
| 1 | FR-27 | Section 2.5 says Completed is a final state, but FR-27 refunds a completed payment. Does the payment change state? | Keep the payment as Completed. Record the refund as a separate refund request with compensating ledger entries. B3 (state diagram) must not add a Completed → Refunded transition. |
| 2 | FR-27 | Can a refund be partial? Is the service fee refunded? Who bears the loss if the biller already received the money? | Full refund of the payment amount only in Phase 1; partial refunds and fee handling are out of scope. |
| 3 | FR-21 | Can Support unblock an account blocked automatically by the velocity rule (FR-19) before the 10 minutes pass? | Yes, Support may unblock early; the action is audited. |
| 4 | FR-20 | Is a Support employee's search or view itself audit-logged? | No in Phase 1, because FR-25 only requires money movements and admin actions. |
| 5 | FR-23 | What is the interval between notification retries? The brief gives only the count (3). | Interval is a configuration value, with a default chosen by the team. |
| 6 | FR-26 | Is reconciliation started automatically each night or manually? Which biller files are in scope (NetCo is optional)? | Automatic nightly run, plus a manual trigger for support; NetCo is out of scope unless the team adds it. |
| 7 | FR-28 | Does "failures per biller" count only Failed, or also Rejected and Unknown? | Count Failed only; Rejected and Unknown are reported separately if needed. |
| 8 | FR-25 | Who may read the audit log (Admin only, or Support too)? | Admin only. |
