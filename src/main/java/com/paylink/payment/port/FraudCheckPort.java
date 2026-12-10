package com.paylink.payment.port;

import java.math.BigDecimal;
import java.util.UUID;

/** Fraud/rule checks before holding funds (FR-11/FR-18/FR-19). */
public interface FraudCheckPort {

    FraudDecision evaluate(UUID customerId, UUID walletId, BigDecimal totalAmount);

    record FraudDecision(boolean allowed, String reason) {
        public static FraudDecision allow() {
            return new FraudDecision(true, "ALLOWED");
        }

        public static FraudDecision block(String reason) {
            return new FraudDecision(false, reason == null ? "BLOCKED" : reason);
        }
    }
}
