Problem Summery:

PayLink holds customers' money in digital wallets, so many things could go wrong:

* A customer charged twice for one  
* Returning held or charged money to the wallet after a failed or cancelled payment   
* Zero double charges and zero negative balances in the concurrency and duplicate tests   
* A customer can’t access wallet balance (available and held) and transaction history

So the big idea is to handle all different situations and satisfy customer needs that require specific services such as bill payment, money transfer, view transaction history ,etc.

# Stakeholders:

* Customer: Pays bills from a wallet using the app.  
* Agent: Runs a shop with a Paylink terminal, charges customers using the app.  
* Biller: Issues bills and receives payments.  
* Admin: Manages billers, services and configuration.  
* Support employee: Investigates complaints and handles problem accounts.  
* SMS provider: External service that delivers SMS messages.  
* PayLink management: Owns the business and its revenue.  
  


  # **PayLink – Functional User Stories**

  ## **US-01: Customer Registration**

**FR:** FR-1  
**Priority:** Must

**User Story:**

As a **Customer**, I want to register for a PayLink account so that I can access wallet services and pay bills digitally.

**Preconditions:**

* The Customer does not already have a PayLink account.  
* The registration service is available.  
* Required registration fields are configured.

**Main Flow:**

1. The Customer opens the registration page.  
2. The Customer enters their name, mobile number, and password.  
3. The system validates the submitted information.  
4. The system creates a new Customer account.  
5. The system creates an associated wallet.  
6. The system assigns the basic verification level.  
7. The system confirms successful registration.

**Alternate Flow:**

\- If the Customer has already entered valid registration information, the system may send an OTP through the SMS Provider to verify the mobile number before activating the account.

**Exception Flow:**

* If the mobile number is already registered, the system rejects registration and displays an appropriate error.  
* If mandatory fields are missing or invalid, the system highlights the invalid fields and requests correction.  
* If account creation fails, the system does not create a partially registered account or an unlinked wallet.

**Postconditions:**

* A new Customer account exists.  
* A wallet is associated with the Customer.  
* The verification level is basic.  
* The configurable daily payment limit is 5,000.00 EGP.

**Acceptance Criteria:**

1. The system shall create exactly one account and one associated wallet after successful registration.  
2. The system shall assign the basic verification level and a daily payment limit of 5,000.00 EGP.  
3. The system shall reject registration when the mobile number already exists.  
4. The system shall reject registration when the name, mobile number, or password is missing.

   ## **US-02: Upgrade Customer Verification Level**

**FR:** FR-2  
**Priority:** Should

**User Story:**

As a **Customer**, I want to upgrade my verification level from basic to verified so that I can access higher daily payment limits.

**Preconditions:**

* The Customer has an active PayLink account.  
* The Customer currently has a basic verification level.  
* The verification service is available.

**Main Flow:**

1. The Customer selects the verification upgrade option.  
2. The system displays the required verification information.  
3. The Customer submits the required documents and information.  
4. The system validates the submitted information.  
5. The verification process approves the Customer.  
6. The system changes the verification level to verified.  
7. The system applies the verified daily payment limit.

**Alternate Flow:**

\- If additional verification information is required, the system allows the Customer to submit the missing information without creating another account.

**Exception Flow:**

* If the submitted information is invalid, the system rejects the verification request.  
* If verification fails, the Customer retains the basic verification level.  
* If the verification service is unavailable, the request remains unapproved until verification can be completed.

**Postconditions:**

* Upon successful verification, the Customer's level becomes verified.  
* The configurable daily payment limit becomes 30,000.00 EGP.  
* The wallet balance and transaction history remain unchanged.

**Acceptance Criteria:**

1. The system shall upgrade a Customer to verified only after successful verification.  
2. The system shall apply a daily limit of 30,000.00 EGP after successful verification.  
3. The system shall retain the basic limit of 5,000.00 EGP if verification fails.  
4. The system shall preserve all existing wallet transactions and balances after an upgrade.

   ## **US-03: View Wallet Balance and Transaction History**

**FR:** FR-3  
**Priority:** Must

**User Story:**

As a **Customer**, I want to view my available balance, held balance, and transaction history so that I can monitor my money and track wallet activities.

**Preconditions:**

* The Customer is registered.  
* The Customer is authenticated.  
* The Customer has an associated wallet.

**Main Flow:**

1. The Customer opens the wallet dashboard.  
2. The system retrieves the Customer's wallet information.  
3. The system calculates the available and held balances from the ledger.  
4. The system retrieves the Customer's transaction history.  
5. The system displays the balances and transaction details.

**Alternate Flow:**

* If the Customer has no previous transactions, the system displays an empty transaction history with a message indicating that no transactions are available.  
* If the Customer has pending transactions, the system displays them with a pending status.

**Exception Flow:**

* If the Customer's session has expired, the system requests authentication.  
* If wallet information cannot be retrieved, the system displays an error instead of displaying incorrect or outdated balances.  
* If the Customer attempts to access another Customer's wallet, the system denies access.

**Postconditions:**

* The Customer can view their wallet balances.  
* The Customer can view their transaction history.  
* No financial records or balances are modified.

**Acceptance Criteria:**

1. The system shall display available and held balances separately in EGP with exactly two decimal places.  
2. The system shall display transaction ID, transaction type, amount, date, and status.  
3. The system shall display pending and successful transactions.  
4. The system shall prevent a Customer from accessing another Customer's wallet or transaction history.

   ## **US-04: Wallet Top-Up**

**FR:** FR-4  
**Priority:** Must

**User Story:**

As a **Customer**, I want to add money to my PayLink wallet using a simulated card payment or Agent cash deposit so that I can fund my wallet and pay bills.

**Preconditions:**

* The Customer is registered and authenticated.  
* The Customer has an associated wallet.  
* At least one top-up method is available.

**Main Flow:**

1. The Customer opens the wallet top-up page.  
2. The Customer selects simulated card payment or Agent cash deposit.  
3. The Customer enters the top-up amount.  
4. The system validates the amount.  
5. The selected payment method processes the top-up.  
6. The system receives successful payment confirmation.  
7. The system creates a credit entry in the ledger.  
8. The system updates the calculated wallet balance.  
9. The system displays a successful top-up confirmation.

**Alternate Flow:**

* For simulated card payments, the Customer completes the simulated card payment process.  
* For cash deposits, the Customer visits an Agent and provides their account information and the deposit amount. The Agent confirms receiving the cash.

**Exception Flow:**

* If simulated card payment fails, the system does not credit the wallet.  
* If the Agent does not confirm receiving the cash, the system does not credit the wallet.  
* If the top-up amount is invalid, the system rejects the request.  
* If the same confirmation is received more than once, the system prevents duplicate credits.

**Postconditions:**

* After successful top-up, a credit entry exists in the ledger.  
* The available balance reflects the credited amount.  
* The transaction is recorded in the transaction history.  
* If the operation fails, no credit is applied.

**Acceptance Criteria:**

1. The system shall support simulated card and Agent cash top-up methods.  
2. The system shall credit the wallet only after successful confirmation.  
3. Every successful top-up shall generate a corresponding ledger credit entry.  
4. The system shall prevent duplicate credits for the same transaction.  
5. The system shall not credit the wallet when payment fails or cash receipt is unconfirmed.

   ## **US-05: Ledger-Based Balance Management**

**FR:** FR-5  
**Priority:** Must

**User Story:**

As an **Admin**, I want every wallet balance change to be recorded in the ledger so that all financial transactions are traceable and wallet balances remain accurate.

**Preconditions:**

* The Customer has an existing wallet.  
* The ledger service is available.  
* A financial operation has been initiated.

**Main Flow:**

1. The system receives a financial operation.  
2. The system validates the operation.  
3. The system creates the corresponding ledger entry or entries.  
4. The system commits the entries successfully.  
5. The system calculates the available and held balances from the ledger entries.  
6. The system records the transaction reference and timestamp.

**Alternate Flow:**

* If a transaction involves reserved money, the system records the corresponding movement between available and held balances.  
* If a transaction is reversed, the system creates compensating ledger entries rather than modifying or deleting previous entries.

**Exception Flow:**

* If ledger entry creation fails, the financial operation must not be completed.  
* If the same financial operation is submitted more than once, the system prevents duplicate ledger entries.  
* If a ledger entry fails validation, the system rejects the operation without changing the calculated balance.

**Postconditions:**

* Every successful financial operation has corresponding ledger entries.  
* Available and held balances are computed from ledger entries.  
* Wallet balances are never overwritten directly.  
* Previous ledger entries remain traceable.

**Acceptance Criteria:**

1. The system shall create ledger entries for every wallet balance change, including top-ups, payments, refunds, and hold-related movements.  
2. The system shall compute available and held balances from the sum of their relevant ledger entries.  
3. The system shall never overwrite wallet balances directly.  
4. Each ledger entry shall contain a unique entry ID, wallet ID, transaction reference, entry type, amount in EGP with exactly two decimal places, and timestamp.  
5. The system shall reject financial operations that cannot be recorded in the ledger.  
6. The system shall prevent duplicate ledger entries for the same transaction.

   ## **US-06: Biller and Service Management**

**FR:** FR-6  
**Priority:** Must

**User Story:**

As an **Admin**, I want to add, edit, and disable billers and services so that PayLink can manage the available bill-payment providers.

**Preconditions:**

* The Admin is authenticated and authorized.  
* The biller management service is available.

**Main Flow:**

1. The Admin opens the biller management dashboard.  
2. The Admin selects add, edit, or disable.  
3. For a new biller, the Admin enters the biller name, service type, required input fields, and status.  
4. For an existing biller, the Admin selects the biller and modifies its information.  
5. The system validates the submitted information.  
6. The system saves the changes.  
7. The system displays a confirmation.

**Alternate Flow:**

* The Admin can disable an individual service while keeping the associated biller active.  
* The Admin can reactivate a previously disabled biller or service.

**Exception Flow:**

* If required configuration information is missing, the system rejects the changes.  
* If the biller already exists, the system prevents duplicate creation.  
* If an Admin attempts to disable a nonexistent biller, the system displays an error.  
* If saving fails, the existing configuration remains unchanged.

**Postconditions:**

* The biller or service configuration is updated.  
* Its active or disabled status is saved.  
* Historical transactions remain available.

**Acceptance Criteria:**

1. The system shall allow an Admin to add, edit, and disable billers and services.  
2. The system shall support ElectroCo, AquaCo, TopUpNet, and optional NetCo.  
3. The system shall preserve historical transactions when a biller is disabled.  
4. The system shall prevent disabled billers and services from accepting new inquiries or payments.  
5. The system shall reject biller creation when mandatory configuration fields are missing.

   ## **US-07: View Available Billers and Required Input Fields**

**FR:** FR-7  
**Priority:** Must

**User Story:**

As a **Customer**, I want to view available billers and the information required by each service so that I can provide the correct details before making a bill inquiry.

**Preconditions:**

* The Customer is registered and authenticated.  
* At least one active biller or service exists.  
* Biller configuration is available.

**Main Flow:**

1. The Customer opens the bill-payment section.  
2. The system retrieves the active billers and services.  
3. The system displays the available billers.  
4. The Customer selects a biller.  
5. The system retrieves the required input fields for that biller.  
6. The system displays the required fields.

**Alternate Flow:**

* If a biller provides multiple services, the Customer selects the required service before entering information.  
* If NetCo is configured and active, it appears in the available billers list.

**Exception Flow:**

* If no active billers exist, the system displays a message indicating that no services are currently available.  
* If a selected biller becomes disabled, the system prevents the Customer from proceeding.  
* If biller configuration cannot be retrieved, the system displays an error rather than incomplete input fields.

**Postconditions:**

* The Customer can view the available billers.  
* The Customer can identify the required input fields for the selected service.  
* No wallet balance or transaction record is modified.

**Acceptance Criteria:**

1. The system shall display all active billers and services.  
2. The system shall display the meter number field for electricity and water services.  
3. The system shall display the phone number field for mobile top-up services.  
4. The system shall dynamically reflect changes made by an Admin to biller configurations.  
5. The system shall not allow inquiries through disabled billers or services.

   ## **US-08: Bill Inquiry and Fee Calculation**

**FR:** FR-8  
**Priority:** Must

**User Story:**

As a **Customer**, I want to inquire about a bill and view its amount, service fee, and total payment amount before confirming payment so that I know exactly how much will be deducted from my wallet.

**Preconditions:**

* The Customer is registered and authenticated.  
* The Customer has an associated wallet.  
* The selected biller and service are active.  
* The required biller input fields are available.  
* The Biller is reachable.

**Main Flow:**

1. The Customer opens the bill-payment section.  
2. The Customer selects a biller and service.  
3. The system displays the required input fields.  
4. The Customer enters the required information, such as a meter number or phone number.  
5. The Customer submits the inquiry.  
6. The system validates the submitted information.  
7. The system sends the inquiry to the Biller.  
8. The Biller returns the bill amount.  
9. The system retrieves the applicable service fee from configuration.  
10. The system calculates the total payment amount.  
11. The system displays the bill amount, service fee, and total amount in EGP.  
12. The Customer can review the amounts before deciding whether to proceed with payment.

**Alternate Flow:**

* If the biller supports multiple services, the Customer can select another active service and submit a new inquiry.  
* If the Biller returns a zero-amount bill, the system displays the returned amount and applies the configured fee rules, provided the inquiry is valid.

**Exception Flow:**

* If mandatory input fields are missing, the system rejects the inquiry and identifies the missing fields.  
* If the meter number or phone number is invalid, the system displays a validation error.  
* If the Biller is unreachable, the system displays an inquiry failure message.  
* If the Biller returns an unsuccessful response, the system does not display the inquiry as successful.  
* If the selected biller is disabled, the system prevents the inquiry.  
* If the transaction amount violates the configured single-payment limits, the system rejects the inquiry.

**Postconditions:**

* A successful inquiry contains the returned bill amount.  
* The applicable service fee is calculated.  
* The total payment amount is displayed to the Customer.  
* No money is deducted from the wallet during the inquiry.  
* No payment is confirmed merely by completing an inquiry.

**Acceptance Criteria:**

1. The system shall retrieve the bill amount from the selected Biller.  
2. The system shall calculate fees using the configured rules:  
   * Electricity: 2.50 EGP.  
   * Water: 2.50 EGP.  
   * Mobile top-up: 1.5% of the transaction amount, with a minimum of 1.00 EGP.  
   * Internet: 2.00 EGP for amounts up to 200.00 EGP and 4.00 EGP for amounts above 200.00 EGP.  
3. The system shall display the bill amount, service fee, and total payment amount before payment confirmation.  
4. The system shall enforce the configured single-payment minimum of 5.00 EGP and maximum of 10,000.00 EGP.  
5. The system shall enforce the applicable daily payment limit: 5,000.00 EGP for basic Customers and 30,000.00 EGP for verified Customers.  
6. The system shall reject inquiries with missing or invalid required fields.  
7. The system shall display an error if the Biller is unreachable or returns an unsuccessful response.  
8. The system shall not deduct money from the wallet during the inquiry.  
9. All fee and limit values shall be maintained in configuration rather than hardcoded.  
   

|  |  |
| :---- | :---- |

