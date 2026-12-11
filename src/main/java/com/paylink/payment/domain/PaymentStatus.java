package com.paylink.payment.domain;

/** Payment lifecycle states. Source of truth: project brief section 2.5. */
public enum PaymentStatus {
    INITIATED(false),
    FUNDS_HELD(false),
    SENT_TO_BILLER(false),
    COMPLETED(true),
    FAILED(false),
    UNKNOWN(false),
    REJECTED(true),
    REFUNDED(true);

    private final boolean terminal;

    PaymentStatus(boolean terminal) {
        this.terminal = terminal;
    }

    public boolean isTerminal() {
        return terminal;
    }
}
