package com.paylink.fraud;

import com.paylink.payment.port.FraudCheckPort;
import com.paylink.payment.port.FraudContext;
import com.paylink.payment.port.FraudRule;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Runs the configured fraud rules in order and stops at the first block (Chain of Responsibility).
 *
 * <p>Rules are Spring beans implementing {@link FraudRule}; their order comes from {@code @Order}.
 * Adding the blocked-account rule does not change the payment service.
 */
@Service
public class FraudCheckChain implements FraudCheckPort {

    private final List<FraudRule> rules;

    public FraudCheckChain(List<FraudRule> rules) {
        this.rules = List.copyOf(rules);
    }

    @Override
    public FraudDecision evaluate(FraudContext context) {
        for (FraudRule rule : rules) {
            FraudDecision decision = rule.evaluate(context);
            if (!decision.allowed()) {
                return decision;
            }
        }
        return FraudDecision.allow();
    }
}
