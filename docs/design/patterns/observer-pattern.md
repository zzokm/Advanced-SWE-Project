# Pattern Note: Observer (Payment Events to Notifications)

## Real problem
When a payment completes or fails, the customer must receive an SMS, a push message and an email (FR-22), and failed messages must be retried (FR-23). The payment code must not know about these providers, and a provider outage must never delay or fail a payment (hard case #5). Reconciliation also needs to react to payment outcomes later, so the number of reactions will grow.

## Before
A direct design would have called the providers from the payment flow. This is an illustrative draft, it was never committed:

```java
// Before (draft): PaymentService calls every provider itself.
payment.complete();
smsProvider.send(customer.phone(), "Payment " + reference + " completed");
pushProvider.send(customer.id(), "Payment completed");
emailProvider.send(customer.email(), "Payment " + reference + " completed");
```

This made Payment depend on every channel and provider, let a slow or failing provider hold up the payment, put the retry rules inside payment code, and forced a change to Payment for every new reaction.

## AI refactoring prompt
Role: Java/Spring architect.
Context: PayLink Phase 2 modular monolith with a RabbitMQ broker in Docker Compose. Payment must announce outcomes. Notifications must react with SMS, push and email, retry failed sends 3 times, then mark them undelivered.
Constraints: a payment never depends on provider availability; events are sent only after the payment is stored; consumers tolerate duplicate events; Payment knows nothing about who listens.
Output: an Observer design based on domain events.
(Summarised. The full prompts are in `docs/prompt-log.md`.)

## AI answer (summary) and critique
The AI proposed that Payment publishes domain events (`payment.completed`, `payment.failed`) through an `EventPublisher` port and that Notifications observes them through a RabbitMQ queue and a listener that routes by event name. Message sending sits behind a provider port with one stub per channel, and the retry rules live in the Notifications module. It recommended RabbitMQ over Kafka and over a transactional outbox (ADR-004).

Critique (draft: edit this into your own words before submitting):
- Kept: events through a broker, publishing only after the transaction commits (done once in `RabbitEventPublisher` so no caller can forget), and a unique key on payment, event and channel so a duplicate event sends nothing twice.
- Weakness: a broker failure after the commit is logged and the event is lost. This is accepted because reconciliation works from the database (ADR-002).
- Weakness: the retry waits inside the consumer thread. This is fine at this scale. A production system would use delayed retry queues.
- Note: recipient contact lookup (`CustomerRecipientContactAdapter`) and biller name lookup (`CatalogBillerNameAdapter`) are wired to the Accounts and Biller Catalog modules. Payment-side lifecycle event publication (`PaymentService` calling `EventPublisher`) is tracked separately under `A-EVT-01`.

## Final code
- `src/main/java/com/paylink/common/events/EventPublisher.java` - the subject side port: announces an event.
- `src/main/java/com/paylink/common/events/rabbit/RabbitEventPublisher.java` - sends after commit and never fails the caller.
- `src/main/java/com/paylink/common/events/rabbit/RabbitEventConfig.java` - exchange, queue and dead-letter queue.
- `src/main/java/com/paylink/notifications/messaging/PaymentEventListener.java` - the observer: reads the queue and routes by event name.
- `src/main/java/com/paylink/notifications/api/NotificationPort.java` and `service/PaymentNotificationService.java` - what the observer does with an event.
- `src/main/java/com/paylink/notifications/service/NotificationDeliveryService.java` - delivery and the FR-23 retry rules.

```java
switch (event.eventName()) {
    case EventNames.PAYMENT_COMPLETED -> notifications.notifyPaymentCompleted(...);
    case EventNames.PAYMENT_FAILED -> notifications.notifyPaymentFailed(...);
    default -> log.warn("Ignoring event {} ({})", event.eventName(), event.eventId());
}
```

## Evidence
- Tests: `PaymentEventListenerTest` (routing by event name), `PaymentNotificationServiceTest` (one message per channel, no duplicate), `NotificationRetryTest` (FR-23 and hard case #5), `RabbitEventPublisherTest` (publish after commit, broker failure contained), `RabbitEventConfigTest` (durable queues and dead-letter queue).
- Config: `paylink.notifications.*` in `application.yml` (retry count and delay, failure reasons, optional stub failure).
- Decision records: `docs/adr/ADR-002-module-communication.md`, `docs/adr/ADR-004-event-broker.md`.

## Folder mapping
Subject side: `com.paylink.common.events` and `com.paylink.common.events.rabbit`. Observer side: `com.paylink.notifications.messaging` (listener), `com.paylink.notifications.api` and `com.paylink.notifications.service`.
