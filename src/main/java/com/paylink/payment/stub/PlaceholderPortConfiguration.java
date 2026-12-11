package com.paylink.payment.stub;

import com.paylink.payment.port.BillInquiryPort;
import com.paylink.payment.port.BillerGatewayPort;
import com.paylink.payment.port.BillerGatewayPort.BillerPaymentResult;
import com.paylink.payment.port.FeeCalculationPort;
import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * TEMPORARY placeholders for ports owned by other modules.
 *
 * <p>The payment API cannot start until the Fees, Biller Integration and Biller Catalog modules
 * provide these ports. This configuration keeps the branch runnable with predictable behaviour:
 *
 * <ul>
 *   <li>fee = 0.00 (the real fee rules in section 2.6 are owned by the Fees module)
 *   <li>biller = confirm immediately (real adapters are owned by Biller Integration)
 *   <li>inquiry = return {@code paylink.ports.stub-bill-amount}, the 350.00 EGP from the brief
 * </ul>
 *
 * <p>The fraud ports are no longer placeholders: the limit and velocity rules are implemented in
 * {@code com.paylink.fraud}.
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
    @ConditionalOnMissingBean(BillerGatewayPort.class)
    public BillerGatewayPort placeholderBillerGateway() {
        return (billerId, reference, amount) -> BillerPaymentResult.confirmed("STUB-" + reference);
    }

    @Bean
    @ConditionalOnMissingBean(BillInquiryPort.class)
    public BillInquiryPort placeholderBillInquiry(
            @Value("${paylink.ports.stub-bill-amount:350.00}") BigDecimal stubBillAmount) {
        return (billerId, serviceId, customerReference) ->
                BillInquiryPort.InquiryResult.success(stubBillAmount);
    }
}
