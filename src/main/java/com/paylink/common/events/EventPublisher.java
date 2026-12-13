package com.paylink.common.events;

/**
 * Publishes a domain event (ADR-002, ADR-004). Inside a transaction the event is sent only after
 * the transaction commits, so a rolled-back payment never produces an event. A broker failure is
 * logged and never fails the caller.
 */
public interface EventPublisher {

    void publish(EventEnvelope<?> event);
}
