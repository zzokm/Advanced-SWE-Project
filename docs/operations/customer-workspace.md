# Customer workspace

The Activity payment link opens a breakdown and state history. Notifications shows the customer's paginated in-app messages, unread count and read state. Both views use the customer workspace API described in the generated OpenAPI document at `/v3/api-docs`.

## API and session

| Method | Path | Result |
| --- | --- | --- |
| GET | `/api/v1/workspace/payments/{id}` | Customer-owned payment, amounts, safe reason and ordered state history |
| GET | `/api/v1/workspace/inbox?page=0` | Up to 20 push-channel messages, total unread count and hasMore |
| POST | `/api/v1/workspace/inbox/{id}/read` | Set read state with `{"read":true}` or `{"read":false}` |

Registration and the sample-account endpoint issue an opaque workspace token in the `X-PayLink-Session` response header. The Next.js proxy stores it in a separate live or preview HttpOnly, SameSite=Strict cookie and forwards it as a bearer credential for workspace requests. Tokens expire after 30 days and only their SHA-256 hashes are stored. A missing or expired credential returns 401. Another customer's payment or message returns 404. An existing browser session created before workspace tokens were introduced needs a new demo wallet session. The preview account is shared synthetic data and has its own cookie.

This is a demo workspace credential. Existing legacy wallet/payment endpoints retain their previous access model and require a separate authentication and authorization project before production use. Do not use this as a production identity system.

## Refund boundaries

Completed payments offer a synthetic refund request in preview mode. Requests are stored in browser session storage, deduplicated by payment ID, and can be approved or rejected in the preview support screen. No ledger credit or live approval occurs. Live submission remains disabled until J-REF-01, R-REF-01 and UY-REF-01 deliver the payment, wallet and authorized support workflows. The support screen is a frontend stub.

## Verification

Run `mvn test` from the repository root. From `frontend/`, run `npm ci`, `npm run lint`, `npm run typecheck`, `npm test`, `npm run build` and `npm run test:e2e`. CI additionally runs the Compose and browser suites. Migration V404 adds workspace sessions and notification read timestamps. Preview data is reseeded independently of live customer records.

The inbox accepts `tab=unread` (default) or `tab=read`. POST `/api/v1/workspace/inbox/read-all` marks all current customer messages read. Preview refund transactions and notices are stored in browser session storage and do not move money. Migration V405 permits wallet notifications without a bill payment link.
