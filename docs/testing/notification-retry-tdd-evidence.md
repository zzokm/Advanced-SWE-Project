# TDD Evidence: Notification Retry (A-TDD-01)

This note records the red/green/cleanup TDD sequence for notification retry and undelivered status (FR-23, hard case #5) in the Notifications module.

## Commit Sequence on `main`

1. **Red — `d58fdf5`** (`test: add failing notification retry tests (FR-23, hard case #5)`)
   - Added `NotificationRetryTest` verifying that a failing provider is retried 3 times (4 total attempts) before marking the delivery `UNDELIVERED` with the failure reason, and that a transient failure succeeding on retry is marked `SENT`.
2. **Green — `9b341e9`** (`feat: retry failed notification delivery 3 times then mark undelivered`)
   - Implemented the retry loop and `UNDELIVERED` state transition in `NotificationDeliveryService`.
3. **Cleanup — `a414bd8`** (`refactor: tidy notification delivery service`)
   - Extracted and tidied delivery attempt and retry handling in `NotificationDeliveryService`.

## Related Pattern & Test Evidence

- Observer pattern note: [`docs/design/patterns/observer-pattern.md`](../design/patterns/observer-pattern.md)
- Pattern-to-folder map: [`docs/design/patterns/pattern-to-folder-map.md`](../design/patterns/pattern-to-folder-map.md)
- Tests: `src/test/java/com/paylink/notifications/service/NotificationRetryTest.java`, `src/test/java/com/paylink/notifications/service/PaymentNotificationRecoveryTest.java`, `src/test/java/com/paylink/integration/CrossModuleAdaptersIntegrationTest.java`
