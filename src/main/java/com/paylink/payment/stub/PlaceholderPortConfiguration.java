package com.paylink.payment.stub;

import com.paylink.payment.port.BillerGatewayPort;
import com.paylink.payment.port.BillerGatewayPort.BillerPaymentResult;
import com.paylink.payment.port.FeeCalculationPort;
import com.paylink.payment.port.FraudCheckPort;
import java.math.BigDecimal;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * TEMPORARY placeholders for ports owned by other modules.
 *
 * <p>The payment API cannot start until the Fees, Fraud and Biller Integration modules provide
 * these three ports. This configuration keeps the branch runnable with predictable behaviour:
 *
 * <ul>
 *   <li>fee = 0.00 (the real fee rules in section 2.6 are owned by the Fees module)
 *   <li>fraud = allow (the velocity/daily-limit rules are added separately)
 *   <li>biller = confirm immediately (real adapters are owned by Biller Integration)
 * </ul>
 *
 * <p>Delete this package (or set {@code paylink.ports.stubs-enabled=false}) once the real adapters
 * are merged. It is not production behaviour and must be named in the report.
 */
@Configuration
@ConditionalOnProperty(
        name = "paylink.ports.stubs-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class PlaceholderPortConfiguration {

    @Bean
    @ConditionalOnMissingBean(FeeCalculationPort.class)
    public FeeCalculationPort placeholderFeeCalculation() {
        return (billerId, serviceId, billAmount) -> new BigDecimal("0.00");
    }

    @Bean
    @ConditionalOnMissingBean(FraudCheckPort.class)
    public FraudCheckPort placeholderFraudCheck() {
        return (customerId, walletId, totalAmount) -> FraudCheckPort.FraudDecision.allow();
    }

    @Bean
    @ConditionalOnMissingBean(BillerGatewayPort.class)
    public BillerGatewayPort placeholderBillerGateway() {
        return (billerId, reference, amount) -> BillerPaymentResult.confirmed("STUB-" + reference);
    }
}
