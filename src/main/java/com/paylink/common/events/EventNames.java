package com.paylink.common.events;

/** Event names from event-contract.md. */
public final class EventNames {

    public static final String PAYMENT_COMPLETED = "payment.completed";
    public static final String PAYMENT_FAILED = "payment.failed";
    public static final String SETTLEMENT_RECEIVED = "settlement.received";

    private EventNames() {}
}
