# **PayLink: User Stories A1-A2 (Problem Summary, Stakeholders, Accounts, Wallet, Catalog)**

**Task:** A1 and A2, Member A (Requirements & Product Lead)  
**Scope:** Problem summary, stakeholders, and FR-1 to FR-8 (8 stories)  
**Actor names (must match the use-case diagram, A4):** Customer, Agent, Admin, Support employee, Biller, SMS provider.

## **Problem summary (A1)**

PayLink holds customers' money in digital wallets, so many things can go wrong:

> * A customer is charged twice for one bill.  
> * Money held or charged for a failed or cancelled payment is not returned to the wallet.  
> * A wallet balance goes negative when two payments arrive at the same moment.  
> * A customer cannot see the wallet balance (available and held) or the transaction history.

The goal is to handle each of these situations correctly and to give customers the services they need: paying bills from a wallet, topping up the wallet, and viewing balances and transaction history. The targets are zero double charges and zero negative balances in the concurrency and duplicate tests.

## **Stakeholders (A1)**

> * **Customer:** Pays bills from a wallet using the app.  
> * **Agent:** Runs a shop with a PayLink terminal and charges customers using the app.  
> * **Biller:** Issues bills and receives payments.  
> * **Admin:** Manages billers, services and configuration.  
> * **Support employee:** Investigates complaints and handles problem accounts.  
> * **SMS provider:** External service that delivers SMS messages.  
> * **PayLink management:** Owns the business and its revenue.

## **FR-1 \- A customer can register and has a basic verification level**

> * **Priority:** Must  
> * **Related hard case(s):** None directly. Registration creates the account and wallet that every hard-case payment depends on.  
> * **User story:** As a **Customer**, I want to **register for a PayLink account**, so that **I can use a wallet and pay bills digitally**.

**Acceptance criteria (Given/When/Then)**

> 1. **Given** a person who has no PayLink account  
>    **When** they submit a name, a valid mobile number and a password  
>    **Then** the system creates exactly one customer account and one EGP wallet linked to it.  
> 2. **Given** registration has succeeded  
>    **When** the account is created  
>    **Then** its verification level is basic and its daily payment limit is 5,000.00 EGP, read from configuration.  
> 3. **Given** a newly registered customer  
>    **When** they view the wallet  
>    **Then** the available balance and held balance are both 0.00 EGP.  
> 4. **Given** a mobile number that is already linked to an account  
>    **When** someone registers with it  
>    **Then** the system rejects the registration with a clear error and creates no new account or wallet.  
> 5. **Given** the name, mobile number or password is missing  
>    **When** the registration is submitted  
>    **Then** the system rejects it, names the missing fields and creates nothing.  
> 6. **Given** a mobile number in an invalid format (for example letters or too few digits)  
>    **When** the registration is submitted  
>    **Then** the system rejects it with a validation error.  
> 7. **Given** the data is valid but account or wallet creation fails  
>    **When** the failure occurs  
>    **Then** neither an account nor a wallet exists afterwards (no partially registered account and no unlinked wallet).

## **FR-2 \- A customer can be upgraded to verified, which raises limits**

> * **Priority:** Should  
> * **Related hard case(s):** None directly. The daily limit it raises is used by the fraud checks of section 2.2 step 4\.  
> * **User story:** As a **Customer**, I want to **upgrade my verification level from basic to verified**, so that **I can pay up to 30,000.00 EGP per day instead of 5,000.00 EGP**.

**Acceptance criteria (Given/When/Then)**

> 1. **Given** a Customer with a basic verification level  
>    **When** they submit the required verification information  
>    **Then** the request is recorded as pending and the level stays basic until it is approved.  
> 2. **Given** a pending upgrade request  
>    **When** the verification is approved  
>    **Then** the level becomes verified and the daily payment limit becomes 30,000.00 EGP, read from configuration.  
> 3. **Given** a Customer who has already paid 4,000.00 EGP today  
>    **When** their upgrade is approved  
>    **Then** the 30,000.00 EGP limit applies immediately and the 4,000.00 EGP already paid still counts toward it.  
> 4. **Given** an upgrade is approved  
>    **When** the level changes  
>    **Then** the wallet balances, ledger entries and transaction history stay exactly as they were.  
> 5. **Given** the submitted information is invalid or the verification fails  
>    **When** the request is processed  
>    **Then** the level stays basic, the limit stays 5,000.00 EGP and the Customer is told why.  
> 6. **Given** a Customer who is already verified  
>    **When** they request an upgrade again  
>    **Then** the system reports that the account is already verified and changes nothing.  
> 7. **Given** the verification step is unavailable  
>    **When** a Customer submits an upgrade request  
>    **Then** the request stays pending, the level stays basic and no limit changes.  
> 8. **Given** an upgrade is approved  
>    **When** the level changes  
>    **Then** the approval is written to the audit log with who and when (see FR-25).

## **FR-3 \- A customer can view wallet balance (available and held) and transaction history**

> * **Priority:** Must  
> * **Related hard case(s):** \#2 (a payment that times out stays held, so the held balance matters), \#4 (the balance never goes negative).  
> * **User story:** As a **Customer**, I want to **view my available balance, held balance and transaction history**, so that **I can monitor my money and track what happened to each payment**.

**Acceptance criteria (Given/When/Then)**

> 1. **Given** a wallet whose ledger holds a top-up credit of 500.00 EGP and a hold of 352.50 EGP  
>    **When** the Customer opens the wallet  
>    **Then** the system shows an available balance of 147.50 EGP and a held balance of 352.50 EGP, shown separately and computed from the ledger entries.  
> 2. **Given** any amount shown on the screen  
>    **When** it is displayed  
>    **Then** it is in EGP with exactly two decimal places.  
> 3. **Given** a wallet with transactions  
>    **When** the Customer opens the transaction history  
>    **Then** each transaction shows its ID, type, amount, date and status, newest first.  
> 4. **Given** payments that are not yet final (for example SentToBiller or Unknown) and payments that ended as Completed, Rejected, Failed or Refunded  
>    **When** the Customer views the history  
>    **Then** every one of them is listed with its current status.  
> 5. **Given** a Customer with no transactions  
>    **When** they open the history  
>    **Then** the system shows an empty list with a message that no transactions are available, and both balances are 0.00 EGP.  
> 6. **Given** a Customer tries to open another Customer's wallet or history  
>    **When** the request is made  
>    **Then** the system denies it and returns no data.  
> 7. **Given** the Customer's session has expired  
>    **When** they open the wallet  
>    **Then** the system asks them to authenticate and shows no wallet data.  
> 8. **Given** the wallet information cannot be retrieved  
>    **When** the Customer opens the wallet  
>    **Then** the system shows an error and never an incorrect or outdated balance, and no balance or ledger entry is changed.

## **FR-4 \- A customer can top up the wallet (simulated card or agent cash)**

> * **Priority:** Must  
> * **Related hard case(s):** None directly. Ignoring a repeated confirmation follows the same idea as hard case \#1.  
> * **User story:** As a **Customer**, I want to **add money to my wallet by simulated card payment or by cash deposit through an Agent**, so that **I have funds to pay my bills**.

**Acceptance criteria (Given/When/Then)**

> 1. **Given** an authenticated Customer with a wallet  
>    **When** they top up 200.00 EGP by simulated card and the card payment succeeds  
>    **Then** a credit ledger entry of 200.00 EGP is created, the available balance increases by 200.00 EGP and the top-up appears in the transaction history.  
> 2. **Given** a Customer who hands 300.00 EGP in cash to an Agent  
>    **When** the Agent confirms receiving the cash  
>    **Then** a credit ledger entry of 300.00 EGP is created and the available balance increases by 300.00 EGP.  
> 3. **Given** the simulated card payment fails  
>    **When** the failure is returned  
>    **Then** no ledger entry is created, the balance does not change and the Customer is told the top-up failed.  
> 4. **Given** the Agent has not confirmed receiving the cash  
>    **When** the Customer checks the wallet  
>    **Then** the wallet has not been credited.  
> 5. **Given** a top-up amount that is zero, negative or has more than two decimal places  
>    **When** the Customer submits it  
>    **Then** the system rejects it and creates nothing.  
> 6. **Given** the same top-up confirmation (same reference) is received twice  
>    **When** the second one arrives  
>    **Then** the wallet is credited only once and the duplicate is ignored.  
> 7. **Given** the ledger entry for a top-up cannot be written  
>    **When** the top-up is processed  
>    **Then** the top-up does not complete and the wallet is not credited.  
> 8. **Given** a user who is not an Agent  
>    **When** they try to confirm a cash deposit  
>    **Then** the system denies the request.

## **FR-5 \- Every balance change creates a ledger entry; balances are computed from the ledger**

> * **Priority:** Must  
> * **Related hard case(s):** \#1 (one payment, one charge), \#4 (the balance never goes negative).  
> * **User story:** As an **Admin**, I want **every wallet balance change recorded in the ledger**, so that **all money movements are traceable and wallet balances stay accurate**.

**Acceptance criteria (Given/When/Then)**

> 1. **Given** any balance change (top-up, hold, hold release, final charge, refund, fee income or agent commission)  
>    **When** it happens  
>    **Then** at least one ledger entry is created for it.  
> 2. **Given** a wallet with ledger entries  
>    **When** its balances are requested  
>    **Then** the available and held balances are computed from the sum of the relevant ledger entries, and no independently stored balance is used.  
> 3. **Given** a balance needs to change  
>    **When** the change is applied  
>    **Then** the system never overwrites a balance and never edits or deletes an existing ledger entry.  
> 4. **Given** a payment of 352.50 EGP is held for a wallet with 500.00 EGP available  
>    **When** the hold is created  
>    **Then** ledger entries move 352.50 EGP from available to held, so available is 147.50 EGP, held is 352.50 EGP and the total is unchanged.  
> 5. **Given** a charge or credit has to be reversed  
>    **When** the reversal is recorded  
>    **Then** compensating ledger entries are added and the original entries remain.  
> 6. **Given** a new ledger entry  
>    **When** it is stored  
>    **Then** it contains a unique entry ID, wallet ID, transaction reference, entry type, an amount in EGP with exactly two decimal places and a timestamp.  
> 7. **Given** a financial operation that cannot be recorded in the ledger  
>    **When** it is processed  
>    **Then** the operation is not completed and the calculated balance does not change.  
> 8. **Given** the same financial operation is submitted twice with the same transaction reference  
>    **When** both are processed  
>    **Then** only one set of ledger entries exists.

## **FR-6 \- An admin can add, edit and disable billers and services**

> * **Priority:** Must  
> * **Related hard case(s):** \#8 (a new biller needs only a new integration and configuration).  
> * **User story:** As an **Admin**, I want to **add, edit and disable billers and their services**, so that **PayLink can control which bill-payment providers are available**.

**Acceptance criteria (Given/When/Then)**

> 1. **Given** an authenticated Admin  
>    **When** they add a biller with a name, service type, required input fields and an active status  
>    **Then** the biller is saved and appears in the catalog. ElectroCo, AquaCo and TopUpNet are configured this way, and NetCo is optional.  
> 2. **Given** an existing biller or service  
>    **When** the Admin edits its details or required input fields  
>    **Then** the change is saved, applies to new inquiries and is written to the audit log (see FR-25).  
> 3. **Given** an active biller or service  
>    **When** the Admin disables it  
>    **Then** new inquiries and payments through it are blocked and all historical transactions stay unchanged and viewable.  
> 4. **Given** a disabled biller or service  
>    **When** the Admin re-enables it  
>    **Then** it becomes available for new inquiries and payments again.  
> 5. **Given** a biller with several services  
>    **When** the Admin disables one service  
>    **Then** the biller and its other services stay active.  
> 6. **Given** the name, service type or a required configuration field is missing  
>    **When** the Admin submits the biller  
>    **Then** the system rejects it and saves nothing.  
> 7. **Given** a biller with the same name already exists  
>    **When** the Admin tries to add it again  
>    **Then** the system prevents the duplicate.  
> 8. **Given** a user who does not have the Admin role  
>    **When** they try to add, edit or disable a biller  
>    **Then** the system denies the request.

## **FR-7 \- A customer can see the list of billers and the input fields each requires**

> * **Priority:** Must  
> * **Related hard case(s):** \#8 (billers and their fields come from configuration, so adding one changes no existing module).  
> * **User story:** As a **Customer**, I want to **see the available billers and the information each service needs**, so that **I can enter the correct details before a bill inquiry**.

**Acceptance criteria (Given/When/Then)**

> 1. **Given** active billers ElectroCo, AquaCo and TopUpNet  
>    **When** the Customer opens the bill-payment section  
>    **Then** the system lists them with their services (NetCo too when it is configured and active).  
> 2. **Given** the Customer selects a biller  
>    **When** its services load  
>    **Then** the system shows the required input fields from its configuration: a meter number for electricity and water, and a phone number for mobile top-up.  
> 3. **Given** a biller with more than one service  
>    **When** the Customer selects it  
>    **Then** the Customer chooses a service before the input fields are shown.  
> 4. **Given** an Admin has changed a biller's input fields or availability  
>    **When** the Customer opens the list again  
>    **Then** the system shows the current configuration without a redeploy.  
> 5. **Given** a disabled biller or service  
>    **When** the Customer views the list  
>    **Then** it is not shown as a payment option.  
> 6. **Given** the Customer has selected a biller that is disabled in the meantime  
>    **When** they try to continue  
>    **Then** the system prevents the inquiry and tells them the service is unavailable.  
> 7. **Given** no active biller exists  
>    **When** the Customer opens the section  
>    **Then** the system shows a message that no services are currently available.  
> 8. **Given** the biller configuration cannot be retrieved  
>    **When** the Customer opens the section  
>    **Then** the system shows an error and never a partial list of input fields.

## **FR-8 \- A customer can run a bill inquiry and see the amount, fee and total before paying**

> * **Priority:** Must  
> * **Related hard case(s):** None directly, because an inquiry happens before a payment is created. Different biller formats relate to \#8.  
> * **User story:** As a **Customer**, I want to **run a bill inquiry and see the bill amount, service fee and total before I pay**, so that **I know exactly how much will leave my wallet**.

**Acceptance criteria (Given/When/Then)**

> 1. **Given** an ElectroCo meter number whose bill is 350.00 EGP  
>    **When** the Customer submits the inquiry  
>    **Then** the system shows a bill amount of 350.00 EGP, a service fee of 2.50 EGP and a total of 352.50 EGP.  
> 2. **Given** the configured fee rules  
>    **When** the fee is calculated  
>    **Then** it is:  
   * electricity and water: fixed 2.50 EGP;  
   * mobile top-up: 1.5% of the amount with a minimum of 1.00 EGP (100.00 EGP gives 1.50 EGP, 20.00 EGP gives 1.00 EGP);  
   * internet: 2.00 EGP up to 200.00 EGP and 4.00 EGP above it (200.00 EGP gives 2.00 EGP, 250.00 EGP gives 4.00 EGP).  
> 3. **Given** a promotion period is active for the selected biller  
>    **When** the inquiry is shown  
>    **Then** the fee is 0.00 EGP and the total equals the bill amount.  
> 4. **Given** a bill amount below 5.00 EGP or above 10,000.00 EGP, or a total above the Customer's remaining daily limit (5,000.00 EGP basic, 30,000.00 EGP verified)  
>    **When** the inquiry is submitted  
>    **Then** the system rejects it with a clear reason.  
> 5. **Given** a required input field is missing or invalid  
>    **When** the inquiry is submitted  
>    **Then** the system rejects it and names the fields to correct.  
> 6. **Given** the Biller is unreachable or returns an unsuccessful response  
>    **When** the inquiry is submitted  
>    **Then** the system shows an inquiry failure message and does not show a successful result.  
> 7. **Given** the selected biller or service is disabled  
>    **When** the inquiry is submitted  
>    **Then** the system prevents it.  
> 8. **Given** an inquiry has completed successfully  
>    **When** the Customer reviews the amounts  
>    **Then** no money has been deducted, no hold or ledger entry exists and no payment has been created.  
> 9. **Given** fee and limit values  
>    **When** they are applied  
>    **Then** they are read from configuration, not hardcoded, and all money uses exact decimal values in EGP with two decimal places.

