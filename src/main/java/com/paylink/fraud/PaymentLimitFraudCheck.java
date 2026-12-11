package com.paylink.fraud;

import com.paylink.payment.port.FraudCheckPort.FraudDecision;
import com.paylink.payment.port.FraudContext;
import com.paylink.payment.port.FraudRule;
import com.paylink.payment.port.PaymentLimitPort;
import com.paylink.payment.port.PaymentLimitPort.LimitCheck;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;

/**
 * Adds the section 2.6 limits to the fraud chain. The numbers and the messages live in
 * {@link PaymentLimitPolicy}, which the inquiry flow also calls, so both paths cannot drift apart.
 */
@Service
@Order(1)
public class PaymentLimitFraudCheck implements FraudRule {

    private final PaymentLimitPort limits;

    public PaymentLimitFraudCheck(PaymentLimitPort limits) {
        this.limits = limits;
    }

    @Override
    public FraudDecision evaluate(FraudContext context) {
        return limits.violation(
                        new LimitCheck(
                                context.customerId(),
                                context.paymentId(),
                                context.billAmount(),
                                context.totalAmount()))
                .map(FraudDecision::block)
                .orElseGet(FraudDecision::allow);
    }
}
