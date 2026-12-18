# Dokploy demo deployment

Deploy the repository from main as a Docker Compose project. Use both Compose files in order, or use a resolved Compose specification built from the two files. Configure the Dokploy HTTPS domain for the frontend service on its internal port 3000. Next.js serves the UI and forwards supported customer requests under /api/v1 to Spring on the private Compose network.

Set PAYLINK_POSTGRES_PASSWORD, PAYLINK_RABBITMQ_PASSWORD, and PAYLINK_DEMO_PASSWORD in the deployment environment using generated values. The demo uses HTTP Basic authentication with username paylink. Share the password privately with demo reviewers. The override removes host port mappings for all services, including the database, broker, mocks, Spring, and frontend. Dokploy should route traffic to the frontend only.

Validate that the public host responds over HTTPS, unauthenticated requests receive a challenge, an authenticated browser loads the UI, and the authenticated API journey can register, top up, inquire, and pay through ElectroCo. Keep the Postgres and RabbitMQ volumes for redeployments. Preserve the assigned database and broker passwords when reusing those volumes.

### Preview reseed startup failure

A redeploy can fail when the preview wallet contains payment transitions or biller calls. The startup seeder must delete those dependent rows for the dedicated preview wallet before deleting its payments, within a transaction. The regression test exercises repeat reseeding with both dependent records. Do not delete live customer data or reset the database to recover. In Dokploy, set the frontend domain to service `frontend`, port `3000`, with automatic port detection disabled. Verify the backend and frontend health checks and the public route after deploying.

Accounting recovery excludes the dedicated preview wallet so synthetic payments cannot create live fee income. The incident fix was verified with the full backend test suite and Spotless. PR #52 merged and Dokploy was switched back to main with auto-deployment enabled.

## Biller signing and callbacks

Set the following in the PayLink Compose environment in Dokploy:

- `ELECTROCO_VERSION=v2` enables the signed ElectroCo mock contract.
- `ELECTROCO_V2_SIGNING_KEY` must be the same secret for the application and ElectroCo mock.
- `TOPUPNET_CALLBACK_SECRET` must be the same secret for the application and TopUpNet mock.

Generate independent random secrets in the deployment environment. Never commit or paste their values into logs. The Compose file passes these values to the corresponding services. Redeploy after changes, then verify a signed ElectroCo inquiry/payment and a TopUpNet callback that changes the payment from UNKNOWN to COMPLETED or FAILED. Duplicate callbacks must not move money again.

The PayLink Dokploy environment was updated with newly generated secrets and v2 enabled on 2026-12-18. The manual deployment reported done. The initial 404 was resolved by configuring the frontend domain with explicit port 3000 and fixing preview reseeding in PR #52. The main deployment at 1943227 returned HTTP 200 for the authenticated homepage, biller catalog and preview account. Signed biller journeys are tested in CI by PR #50.
