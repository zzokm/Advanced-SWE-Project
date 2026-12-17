package com.paylink.payment;

import com.paylink.accounts.api.WalletOperations;
import com.paylink.audit.api.AuditPort;
import com.paylink.common.events.EventPublisher;
import com.paylink.payment.biller.TimedBillerGateway;
import com.paylink.payment.port.AgentValidationPort;
import com.paylink.payment.port.BillInquiryPort;
import com.paylink.payment.port.BillerCallRecorder;
import com.paylink.payment.port.BillerGatewayPort;
import com.paylink.payment.port.FeeCalculationPort;
import com.paylink.payment.port.FraudCheckPort;
import com.paylink.payment.port.PaymentCompletionListener;
import com.paylink.payment.port.PaymentLimitPort;
import com.paylink.payment.port.PaymentRepositoryPort;
import com.paylink.payment.port.PaymentTransitionRecorder;
import com.paylink.payment.service.PaymentService;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Wires the payment service to its persistence adapter, wallet and outbound ports. */
@Configuration
@EnableScheduling
public class PaymentConfiguration {

    private TimedBillerGateway timedBillerGateway;

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public PaymentService paymentService(
            PaymentRepositoryPort payments,
            WalletOperations wallet,
            FraudCheckPort fraud,
            FeeCalculationPort fees,
            BillerGatewayPort rawBillerGateway,
            BillInquiryPort billInquiry,
            PaymentLimitPort limits,
            Clock clock,
            EventPublisher events,
            PaymentTransitionRecorder transitions,
            BillerCallRecorder billerCalls,
            AuditPort audit,
            PaymentCompletionListener completion,
            AgentValidationPort agents,
            @Value("${paylink.payment.biller-timeout-ms:10000}") long billerTimeoutMillis) {
        // Every biller call goes through the section 2.6 timeout, so no adapter has to remember it.
        this.timedBillerGateway =
                new TimedBillerGateway(rawBillerGateway, billerTimeoutMillis, billerCalls);
        return new PaymentService(
                payments,
                wallet,
                fraud,
                fees,
                timedBillerGateway,
                billInquiry,
                limits,
                clock,
                events,
                transitions,
                audit,
                completion,
                agents);
    }

    @jakarta.annotation.PreDestroy
    public void shutdownBillerExecutor() {
        if (timedBillerGateway != null) {
            timedBillerGateway.destroy();
        }
    }
}
