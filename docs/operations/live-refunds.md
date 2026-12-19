# Live completed-payment refunds

FR-27 supports full refunds of completed payments. A customer requests a refund from payment details, then a support operator approves or rejects it. The original payment remains COMPLETED. Approval calls the wallet refund port and creates one linked REFUND ledger credit for the original charged amount, including the fee. The refund has its own REF reference. Repeating the same decision returns the recorded outcome; changing a final decision is a conflict. The decision, credit, audit and in-app notification are committed together.

## API

Customer workspace requests use the existing bearer workspace session. The frontend proxy supplies it from the HTTP-only cookie.

- POST /api/v1/workspace/refunds/{paymentId} with a JSON body containing reason.
- GET /api/v1/workspace/refunds/{paymentId} returns a refund wrapper, or null when none exists.
- GET /api/v1/workspace/refunds?page=0 lists the customer’s requests.
- GET /api/v1/support/refunds?page=0 lists pending requests.
- POST /api/v1/support/refunds/{id}/approve or /reject with a JSON reason records a decision.

Reasons are required and limited to 500 characters. A customer cannot request another customer’s payment. Only completed payments are eligible. Repeating a request returns the existing request. The database uniquely links one request to each payment.

## Support access

The frontend support queue is available from Refunds in the sidebar. Configure a strong, unique PAYLINK_SUPPORT_TOKEN in the frontend environment in Dokploy and redeploy. The operator enters the token and their actor ID to open the queue. The app stores the actor ID and token in browser local storage after successful access. Closing support access clears both. A failed automatic access check returns to the sign-in form and clears the saved credentials. Use a trusted browser profile. Leave the variable unset to disable access through the frontend.

The frontend validates the token before forwarding the ADR-005 SUPPORT role and actor ID. The backend role check trusts these headers. Keep the backend on the private Compose network and restrict access to the frontend and support token. This shared-token arrangement is intended for the project demo; production requires individual authenticated identities and a trusted gateway. Never put tokens in source control or public environment variables.

## Verification

Run the backend refund integration tests and frontend component tests. In a running stack, request a refund from a completed payment, open the support queue, approve it, then check the wallet activity, original payment and notification inbox. Repeat approval and confirm only one ledger credit exists. Reject a second request and confirm no credit. Migration V406 creates the refund request table.
