# ADR-004: Event broker

| Field | Value |
|---|---|
| Status | Accepted by Member D; pending team review |
| Date | 2026-12-13 |
| Owner | Member D (Andrew), Notifications and Reconciliation |
| Related | ADR-001, ADR-002, `docs/design/quality-analysis.md`, brief section 3.4 |

## Context

ADR-002 decided that side effects of a payment (notifications, reconciliation) are domain events, delivered in-process first. The brief (section 3.4) requires Notifications and Reconciliation to evolve to an event-driven or service-based style, running in Docker Compose, with an ADR that explains the choice and the alternatives.

What the broker has to provide:

- Durable delivery. `quality-analysis.md` lists durable event delivery as missing today.
- Consumers that can safely receive a message more than once (ADR-002: idempotent by event or payment ID).
- Bounded retry, with messages that keep failing set aside instead of blocking the others.
- One service in `docker-compose.yml` that a small team can run and explain.
- Throughput well above the brief's 100 payments per second.

The application is a Java 21 Spring Boot modular monolith on PostgreSQL.

## Options considered

### Option A - RabbitMQ (chosen)

- **Pros**: acknowledgements per message and dead-letter queues fit bounded retry; durable queues; one container with a management UI that can be shown in the demo; Spring Boot has built-in AMQP support; throughput is far above the requirement.
- **Cons**: a new component to run (container, health check, credentials); no event replay by default; events must be published only after the payment state is stored, or they can be lost.

### Option B - Apache Kafka

- **Pros**: durable log with replay; very high throughput; partitions allow later scaling.
- **Cons**: heavier to run and operate; replay and horizontal scale are not required here; retry and dead-letter handling are built in the client rather than provided by the broker; more concepts to learn (partitions, offsets, consumer groups) for little benefit at this size.

### Option C - Transactional outbox in PostgreSQL, no broker

- **Pros**: no new container; the event row is written in the same transaction as the payment.
- **Cons**: needs a polling job inside the application; does not separate Notifications and Reconciliation from the application, so on its own it does not meet the brief's "broker or equivalent service split"; adds read load to the same database.

## Decision

Use **RabbitMQ**.

1. Add a `rabbitmq` service (the official image with the management plugin) to `docker-compose.yml`, with a health check. The `app` service waits for it to be healthy.
2. The Payment module publishes domain events (payment completed, failed or refunded, and `UNKNOWN` resolved) only after the payment state is stored, as ADR-002 requires.
3. The owner of Notifications and Reconciliation defines the event names and payloads and documents them in the repository.
4. Notifications and Reconciliation consume the events. Consumers are idempotent by event or payment ID.
5. A message that keeps failing is moved to a dead-letter queue instead of blocking the queue.
6. **Audit does not use the broker.** The non-functional requirements (C5) require audit records in the same database transaction as the money movement, or through a transactional outbox, so a lost event cannot lose an audit record.
7. Reconciliation changes `Unknown` payments through the Payment module's port, not through the broker.

## Consequences

- Positive: the event-driven requirement is met without changing the payment core; failures in notification delivery cannot block a payment; the demo can show messages in the broker.
- Negative: one more container to start, monitor and document; delivery is at-least-once, so every consumer must tolerate duplicates.
- Mitigation: store the payment state before publishing; make consumers idempotent; reconcile from the database, not from the event stream.
- Open: how the notification retry rule (3 attempts, then undelivered) uses the broker's retry features is decided during implementation and recorded in the Notifications documentation.

## Links

- `docs/adr/ADR-002-module-communication.md`
- `docs/design/quality-analysis.md`
- `docs/requirements/C5-non-functional-requirements.md`
