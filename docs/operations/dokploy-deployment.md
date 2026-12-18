# Dokploy demo deployment

Deploy the repository from main as a Docker Compose project. Use both Compose files in order, or use a resolved Compose specification built from the two files. Configure the Dokploy HTTPS domain for the frontend service on its internal port 3000. Next.js serves the UI and forwards supported customer requests under /api/v1 to Spring on the private Compose network.

Set PAYLINK_POSTGRES_PASSWORD, PAYLINK_RABBITMQ_PASSWORD, and PAYLINK_DEMO_PASSWORD in the deployment environment using generated values. The demo uses HTTP Basic authentication with username paylink. Share the password privately with demo reviewers. The override removes host port mappings for all services, including the database, broker, mocks, Spring, and frontend. Dokploy should route traffic to the frontend only.

Validate that the public host responds over HTTPS, unauthenticated requests receive a challenge, an authenticated browser loads the UI, and the authenticated API journey can register, top up, inquire, and pay through ElectroCo. Keep the Postgres and RabbitMQ volumes for redeployments. Preserve the assigned database and broker passwords when reusing those volumes.

### Preview reseed startup failure

A redeploy can fail when the preview wallet contains payment transitions or biller calls. The startup seeder must delete those dependent rows for the dedicated preview wallet before deleting its payments, within a transaction. The regression test exercises repeat reseeding with both dependent records. Do not delete live customer data or reset the database to recover. In Dokploy, set the frontend domain to service `frontend`, port `3000`, with automatic port detection disabled. Verify the backend and frontend health checks and the public route after deploying.

Accounting recovery excludes the dedicated preview wallet so synthetic payments cannot create live fee income. The incident fix was verified with the full backend test suite and Spotless. The temporary incident branch must be switched back to main after PR #52 merges.
