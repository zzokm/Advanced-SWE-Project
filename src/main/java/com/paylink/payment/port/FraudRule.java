package com.paylink.payment.port;

import com.paylink.payment.port.FraudCheckPort.FraudDecision;

/**
 * One independent fraud or limit rule. Rules are composed by {@code FraudCheckChain}; a rule never
 * calls another rule.
 */
public interface FraudRule {

    FraudDecision evaluate(FraudContext context);
}
