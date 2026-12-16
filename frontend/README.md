# PayLink web

From the repository root, run `docker compose up -d --build` and open [the wallet](http://localhost:3000). The same Compose stack starts Spring, PostgreSQL, RabbitMQ, and the biller mocks. The frontend forwards its customer API requests to Spring using the server-side PAYLINK_API_ORIGIN value.

To develop against a running backend, run `npm ci` and `npm run dev` in this directory using the Node version in .node-version. The default backend origin is http://localhost:8080.

Create a demo wallet, top up 500.00 EGP with the demo card, choose ElectroCo and Electricity bill, enter a test meter number, review the quote, and confirm. Preview mode shows sample activity, TopUpNet outcomes, and a refund request demonstration.

Run `npm run lint`, `npm run typecheck`, `npm test`, and `npm run build`. Install test browsers with `npx playwright install` and run `npm run build` followed by `npm run test:e2e` for fixture-based browser tests. Set PAYLINK_E2E_URL=http://localhost:3000 while Compose is running to exercise live ElectroCo on phone and desktop.

For rollback, retain the last working frontend and backend image tags. If either release fails, select the prior images in a Compose override and recreate the affected services with `docker compose up -d --no-build` using the same volumes. Confirm the wallet renders, the frontend catalog route responds, the backend health endpoint reports UP, and the ElectroCo journey still passes. Do not remove volumes during rollback. Spring’s demo customer endpoints use identifiers rather than authentication. Keep the demo stack local.

CI also rehearses recovery from an invalid frontend backend address. It restores the original Compose configuration and checks the frontend API and Spring health. Image rollback to a previous version uses the retained image tags described above.
