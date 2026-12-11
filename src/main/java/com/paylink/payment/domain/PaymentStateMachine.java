package com.paylink.payment.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Enforces the only allowed transitions from brief section 2.5.
 *
 * <p>Unknown must never go directly to Refunded.
 */
public final class PaymentStateMachine {

    private static final Map<PaymentStatus, Set<PaymentStatus>> ALLOWED = new EnumMap<>(PaymentStatus.class);

    static {
        ALLOWED.put(PaymentStatus.INITIATED, EnumSet.of(PaymentStatus.FUNDS_HELD, PaymentStatus.REJECTED));
        ALLOWED.put(PaymentStatus.FUNDS_HELD, EnumSet.of(PaymentStatus.SENT_TO_BILLER));
        ALLOWED.put(PaymentStatus.SENT_TO_BILLER,
                EnumSet.of(PaymentStatus.COMPLETED, PaymentStatus.FAILED, PaymentStatus.UNKNOWN));
        ALLOWED.put(PaymentStatus.UNKNOWN, EnumSet.of(PaymentStatus.COMPLETED, PaymentStatus.FAILED));
        ALLOWED.put(PaymentStatus.FAILED, EnumSet.of(PaymentStatus.REFUNDED));
        ALLOWED.put(PaymentStatus.COMPLETED, EnumSet.noneOf(PaymentStatus.class));
        ALLOWED.put(PaymentStatus.REJECTED, EnumSet.noneOf(PaymentStatus.class));
        ALLOWED.put(PaymentStatus.REFUNDED, EnumSet.noneOf(PaymentStatus.class));
    }

    private PaymentStateMachine() {}

    public static boolean canTransition(PaymentStatus from, PaymentStatus to) {
        return ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    public static PaymentTransition transition(PaymentStatus from, PaymentStatus to, String reason) {
        if (!canTransition(from, to)) {
            throw new IllegalStateException("Invalid payment transition: " + from + " -> " + to);
        }
        return new PaymentTransition(from, to, reason);
    }

    public static Set<PaymentStatus> allowedFrom(PaymentStatus from) {
        return EnumSet.copyOf(ALLOWED.getOrDefault(from, Set.of()));
    }
}
