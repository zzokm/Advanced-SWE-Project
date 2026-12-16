# Local deployment, health check and rollback

This runbook covers the existing Docker Compose stack and the application image. It supports **UY-DEP-01**. CI runs the same Compose health check and a rollback rehearsal after the register, top-up, inquiry and ElectroCo payment journey.

## Start the stack

From the repository root, build and start the services:

```powershell
docker compose up -d --build
docker compose ps
```

Wait until the `app`, database, broker and biller mock containers report healthy. Check the application directly:

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
```

The API should report `UP`. Run the Compose acceptance journey:

```powershell
python scripts/compose_journey.py
```

## Deploy a tagged application image

Keep the currently deployed image available locally before changing versions. Build and tag the candidate image, then select it for Compose:

```powershell
docker build -t paylink-backend:release-candidate .
$env:PAYLINK_APP_IMAGE = "paylink-backend:release-candidate"
docker compose up -d --no-build --force-recreate app
```

Wait for `docker compose ps` to show the app as healthy and verify `http://localhost:8080/actuator/health`. Keep the previous image tag so it remains available for rollback.

## Roll back the application image

Set the image variable to the previously healthy tag, recreate only the app container, and verify health again:

```powershell
$env:PAYLINK_APP_IMAGE = "paylink-backend:previous"
docker compose up -d --no-build --force-recreate app
docker compose ps
Invoke-RestMethod http://localhost:8080/actuator/health
```

The rollback rehearsal in CI builds a temporary image with a failing health check, verifies Compose reports it unhealthy, restores the image that was running before the test, and waits for it to become healthy. Run it manually only after the Compose stack and app health check are up:

```powershell
python scripts/compose_rollback_rehearsal.py
```

The rehearsal recreates only the `app` service. It does not remove or reset database or broker volumes. Do not use `docker compose down -v` for a routine application rollback. An image rollback does not reverse Flyway migrations. Database changes must remain backward compatible during rollout, or be recovered through an explicitly prepared database backup and recovery procedure.

## Current validation boundary

The application image rollback rehearsal is automated in CI, where Docker Compose is available. The development workspace used to prepare this change does not have Docker installed, so the local Compose deployment and rollback commands have not been executed here. The CI run is required to confirm them before this task is considered complete.
